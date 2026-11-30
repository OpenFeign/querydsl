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

import static fluentq.sql.vector.VectorOperatorSqlPatterns.createCockroachDBOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createDB2OperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createDuckDBOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createMariaDBOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createMySQLOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createOracleOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createPGvectorOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createSQLServerOperatorTemplates;
import static fluentq.sql.vector.VectorOperatorSqlPatterns.createSingleStoreOperatorTemplates;

import com.google.auto.service.AutoService;
import fluentq.core.types.Operator;
import fluentq.sql.CockroachDBTemplates;
import fluentq.sql.DB2Templates;
import fluentq.sql.DuckDBTemplates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.OracleTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SingleStoreTemplates;
import fluentq.sql.types.Type;
import fluentq.vector.VectorOps;
import java.util.Map;
import java.util.function.Consumer;

/** Adds the vector distance patterns and binds the vector types of vector columns. */
@AutoService(SQLTemplatesExtension.class)
public final class VectorTemplatesExtension implements SQLTemplatesExtension {

  @Override
  public void register(Registry registry) {
    registry
        .registerDialect(
            PostgreSQLTemplates.class,
            vector(PGvectorType.DEFAULT, createPGvectorOperatorTemplates()))
        .registerDialect(
            CockroachDBTemplates.class,
            vector(PGvectorType.DEFAULT, createCockroachDBOperatorTemplates()))
        .registerDialect(
            MySQLTemplates.class, vector(MySQLVectorType.DEFAULT, createMySQLOperatorTemplates()))
        .registerDialect(
            MariaDBTemplates.class,
            vector(MariaDBVectorType.DEFAULT, createMariaDBOperatorTemplates()))
        .registerDialect(
            SingleStoreTemplates.class,
            vector(SingleStoreVectorType.DEFAULT, createSingleStoreOperatorTemplates()))
        .registerDialect(
            OracleTemplates.class,
            vector(OracleVectorType.DEFAULT, createOracleOperatorTemplates()))
        .registerDialect(
            SQLServer2012Templates.class,
            vector(SQLServerVectorType.DEFAULT, createSQLServerOperatorTemplates()))
        .registerDialect(
            DB2Templates.class, vector(DB2VectorType.DEFAULT, createDB2OperatorTemplates()))
        .registerDialect(
            DuckDBTemplates.class,
            c ->
                c.bindTypeToColumns(
                        DuckDBVectorType.DEFAULT, VectorColumns::isVectorPath, VectorOps.values())
                    .add(createDuckDBOperatorTemplates()));
  }

  private static Consumer<Contribution> vector(Type<?> type, Map<Operator, String> patterns) {
    return c ->
        c.bindTypeToColumns(type, VectorColumns::isVectorByColumnTypeOrPath, VectorOps.values())
            .add(patterns);
  }
}
