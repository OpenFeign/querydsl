/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * http://www.apache.org/licenses/LICENSE-2.0
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package fluentq.sql.vector;

import static fluentq.sql.vector.QMixedDocument.mixedDocument;
import static fluentq.sql.vector.VectorDialects.createVectorOnlyConfiguration;
import static fluentq.vector.VectorExpressions.createConstantVector;
import static org.assertj.core.api.Assertions.assertThat;

import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLQuery;
import fluentq.sql.dml.SQLInsertClause;
import fluentq.sql.dml.SQLUpdateClause;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PGobject;

class VectorColumnsTest {

  private static final float[] SAMPLE_EMBEDDING = {1, 0, 0.5f};

  @Test
  void bindsTheVectorTypeForVectorColumnsOnly() throws SQLException {
    var configuration = createVectorOnlyConfiguration(PostgreSQLTemplates.builder());
    List<String> calls = new ArrayList<>();
    var statement = createCallRecordingStatement(calls);

    configuration.set(statement, mixedDocument.embedding, 1, SAMPLE_EMBEDDING);
    configuration.set(statement, mixedDocument.scores, 2, SAMPLE_EMBEDDING);
    configuration.set(statement, mixedDocument.weights, 3, SAMPLE_EMBEDDING);
    configuration.set(statement, null, 4, SAMPLE_EMBEDDING);

    assertThat(calls)
        .containsExactly(
            "setObject(1, vector)",
            "createArrayOf(float4)",
            "setArray(2)",
            "createArrayOf(float4)",
            "setArray(3)",
            "createArrayOf(float4)",
            "setArray(4)");
  }

  @Test
  void rendersVectorLiteralForVectorColumnOfMixedTable() {
    var configuration = createVectorOnlyConfiguration(PostgreSQLTemplates.builder());
    configuration.setUseLiterals(true);

    var sql =
        new SQLQuery<Void>(configuration)
            .select(mixedDocument.id)
            .from(mixedDocument)
            .orderBy(mixedDocument.embedding.cosineDistance(SAMPLE_EMBEDDING).asc())
            .getSQL()
            .getSQL();

    assertThat(sql).endsWith("order by (mixed_document.embedding <=> '[1.0,0.0,0.5]'::vector) asc");
  }

  @Test
  void rendersVectorLiteralForConstantVectorWrittenBeforeTheColumn() {
    var configuration = createVectorOnlyConfiguration(PostgreSQLTemplates.builder());
    configuration.setUseLiterals(true);

    var sql =
        new SQLUpdateClause((Connection) null, configuration, mixedDocument)
            .set(
                mixedDocument.score,
                createConstantVector(SAMPLE_EMBEDDING).cosineDistance(mixedDocument.embedding))
            .getSQL()
            .get(0)
            .getSQL();

    assertThat(sql).endsWith("set score = ('[1.0,0.0,0.5]'::vector <=> embedding)");
  }

  @Test
  void rendersVectorLiteralForValuesInsertedWithoutColumns() {
    var configuration = createVectorOnlyConfiguration(PostgreSQLTemplates.builder());
    configuration.setUseLiterals(true);

    var sql =
        new SQLInsertClause((Connection) null, configuration, QDocument.document)
            .values(1L, "title", SAMPLE_EMBEDDING)
            .getSQL()
            .get(0)
            .getSQL();

    assertThat(sql).endsWith("values (1, 'title', '[1.0,0.0,0.5]'::vector)");
  }

  private static PreparedStatement createCallRecordingStatement(List<String> calls) {
    var connection =
        (Connection)
            Proxy.newProxyInstance(
                Connection.class.getClassLoader(),
                new Class<?>[] {Connection.class},
                (proxy, method, args) -> {
                  calls.add("%s(%s)".formatted(method.getName(), args[0]));
                  return null;
                });
    return (PreparedStatement)
        Proxy.newProxyInstance(
            PreparedStatement.class.getClassLoader(),
            new Class<?>[] {PreparedStatement.class},
            (proxy, method, args) -> {
              switch (method.getName()) {
                case "getConnection" -> {
                  return connection;
                }
                case "setObject" ->
                    calls.add(
                        "setObject(%s, %s)".formatted(args[0], ((PGobject) args[1]).getType()));
                default -> calls.add("%s(%s)".formatted(method.getName(), args[0]));
              }
              return null;
            });
  }
}
