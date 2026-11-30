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
import fluentq.vector.VectorOps;

/** Adds the vector distance patterns and binds the vector types of vector columns. */
public final class VectorTemplatesExtension implements SQLTemplatesExtension {

  @Override
  public void register(Registry registry) {
    registry
        .dialect(
            PostgreSQLTemplates.class,
            c ->
                c.addColumnType(PGvectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createPGvectorOperatorTemplates()))
        .dialect(
            CockroachDBTemplates.class,
            c ->
                c.addColumnType(PGvectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createCockroachDBOperatorTemplates()))
        .dialect(
            MySQLTemplates.class,
            c ->
                c.addColumnType(
                        MySQLVectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createMySQLOperatorTemplates()))
        .dialect(
            MariaDBTemplates.class,
            c ->
                c.addColumnType(
                        MariaDBVectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createMariaDBOperatorTemplates()))
        .dialect(
            SingleStoreTemplates.class,
            c ->
                c.addColumnType(
                        SingleStoreVectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createSingleStoreOperatorTemplates()))
        .dialect(
            OracleTemplates.class,
            c ->
                c.addColumnType(
                        OracleVectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createOracleOperatorTemplates()))
        .dialect(
            SQLServer2012Templates.class,
            c ->
                c.addColumnType(
                        SQLServerVectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createSQLServerOperatorTemplates()))
        .dialect(
            DB2Templates.class,
            c ->
                c.addColumnType(DB2VectorType.DEFAULT, VectorColumns::isVector, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createDB2OperatorTemplates()))
        .dialect(
            DuckDBTemplates.class,
            c ->
                c.addColumnType(
                        DuckDBVectorType.DEFAULT, VectorColumns::isVectorPath, VectorOps.values())
                    .add(VectorOperatorSqlPatterns.createDuckDBOperatorTemplates()));
  }
}
