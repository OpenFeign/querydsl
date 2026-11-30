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
import static org.assertj.core.api.Assertions.assertThat;

import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLQueryFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("fluentq.core.testutil.PostgreSQL")
class PostgreSQLMixedColumnsTest {

  @Test
  void storesVectorAndRealArrayColumnsOfOneTable() throws Exception {
    try (var connection = PostgreSQLVectorTest.openPgvectorConnection()) {
      try (var statement = connection.createStatement()) {
        statement.execute("create extension if not exists vector");
        statement.execute("drop table if exists mixed_document");
        statement.execute(
            "create table mixed_document (id bigint primary key, score double precision,"
                + " embedding vector(3), scores real[], weights real[])");
      }
      var queryFactory =
          new SQLQueryFactory(
              createVectorOnlyConfiguration(PostgreSQLTemplates.builder()), () -> connection);

      queryFactory
          .insert(mixedDocument)
          .set(mixedDocument.id, 1L)
          .set(mixedDocument.embedding, new float[] {1, 0, 0})
          .set(mixedDocument.scores, new float[] {0.5f, 0.25f})
          .set(mixedDocument.weights, new float[] {2})
          .execute();

      var row =
          queryFactory
              .select(
                  mixedDocument.embedding,
                  mixedDocument.scores,
                  mixedDocument.weights,
                  mixedDocument.embedding.cosineDistance(new float[] {0, 1, 0}))
              .from(mixedDocument)
              .fetchOne();

      assertThat(row.get(mixedDocument.embedding)).containsExactly(1, 0, 0);
      assertThat(row.get(mixedDocument.scores)).containsExactly(0.5f, 0.25f);
      assertThat(row.get(mixedDocument.weights)).containsExactly(2);
      assertThat(row.get(3, Double.class)).isEqualTo(1.0);
    }
  }
}
