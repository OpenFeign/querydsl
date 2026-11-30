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

import static fluentq.sql.SQLDialects.findDialectsContributedBy;
import static fluentq.sql.SQLDialects.findRegisteredServiceClassNames;
import static fluentq.sql.vector.VectorDialects.createVectorOnlyConfiguration;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import fluentq.codegen.Extension;
import fluentq.core.types.dsl.NumberExpression;
import fluentq.spatial.SpatialOps;
import fluentq.sql.CockroachDBTemplates;
import fluentq.sql.Configuration;
import fluentq.sql.DB2Templates;
import fluentq.sql.DuckDBTemplates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.OracleTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLQuery;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SingleStoreTemplates;
import fluentq.vector.VectorOps;
import fluentq.vector.apt.FloatArrayVectorPathExtension;
import org.junit.jupiter.api.Test;

class VectorTemplatesTest {

  private static final float[] QUERY_EMBEDDING = {1, 0, 0.5f};

  private static final QDocument document = new QDocument("d");

  @Test
  void registersForTheSupportedDialectsOnly() {
    assertThat(
            findDialectsContributedBy(
                new VectorTemplatesExtension(),
                templates -> templates.getTemplate(VectorOps.DIMENSION_COUNT) != null))
        .containsExactlyInAnyOrder(
            CockroachDBTemplates.class,
            DB2Templates.class,
            DuckDBTemplates.class,
            MariaDBTemplates.class,
            MySQLTemplates.class,
            OracleTemplates.class,
            PostgreSQLTemplates.class,
            SQLServer2012Templates.class,
            SingleStoreTemplates.class);
  }

  @Test
  void registersItsServicesWithServiceLoader() {
    assertThat(findRegisteredServiceClassNames(SQLTemplatesExtension.class))
        .contains(VectorTemplatesExtension.class.getName());
    assertThat(findRegisteredServiceClassNames(Extension.class))
        .contains(
            SqlVectorCodegenExtension.class.getName(),
            FloatArrayVectorPathExtension.class.getName());
  }

  @Test
  void plainTemplatesCombineTheDiscoveredExtensions() {
    var templates = new Configuration(new PostgreSQLTemplates()).getTemplates();

    assertThat(String.valueOf(templates.getTemplate(VectorOps.L2_DISTANCE)))
        .isEqualTo("({0} <-> {1})");
    assertThat(String.valueOf(templates.getTemplate(SpatialOps.AREA))).isEqualTo("ST_Area({0})");
    assertThat(templates.getCustomTypes())
        .noneMatch(type -> type.getReturnedClass().equals(float[].class));
  }

  @Test
  void rendersPgvectorOperatorsAndFunctionsAsSql() {
    var postgreSQL = createVectorOnlyConfiguration(PostgreSQLTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(postgreSQL, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("(d.embedding <-> ?)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.l2SquaredDistance(QUERY_EMBEDDING)))
        .isEqualTo("((d.embedding <-> ?) ^ 2)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.cosineDistance(QUERY_EMBEDDING)))
        .isEqualTo("(d.embedding <=> ?)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.innerProduct(QUERY_EMBEDDING)))
        .isEqualTo("((d.embedding <#> ?) * -1)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.negativeInnerProduct(QUERY_EMBEDDING)))
        .isEqualTo("(d.embedding <#> ?)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.l1Distance(QUERY_EMBEDDING)))
        .isEqualTo("(d.embedding <+> ?)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.dimensionCount()))
        .isEqualTo("vector_dims(d.embedding)");
    assertThat(renderSelectClauseSql(postgreSQL, embedding.l2Norm()))
        .isEqualTo("vector_norm(d.embedding)");
    assertThat(PGvectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("'[1.0,0.0,0.5]'::vector");
  }

  @Test
  void rendersVectorExpressionsAsCockroachDBSql() {
    var cockroachDB = createVectorOnlyConfiguration(CockroachDBTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(cockroachDB, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("(d.embedding <-> ?)");
    assertThat(renderSelectClauseSql(cockroachDB, embedding.negativeInnerProduct(QUERY_EMBEDDING)))
        .isEqualTo("(d.embedding <#> ?)");
    assertThat(renderSelectClauseSql(cockroachDB, embedding.l1Distance(QUERY_EMBEDDING)))
        .isEqualTo("l1_distance(d.embedding, ?)");
    assertThat(renderSelectClauseSql(cockroachDB, embedding.l2Norm()))
        .isEqualTo("vector_norm(d.embedding)");
  }

  @Test
  void rendersVectorExpressionsAsOracleSql() {
    var oracle = createVectorOnlyConfiguration(OracleTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(oracle, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance(d.embedding, ?, EUCLIDEAN)");
    assertThat(renderSelectClauseSql(oracle, embedding.l2SquaredDistance(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance(d.embedding, ?, EUCLIDEAN_SQUARED)");
    assertThat(renderSelectClauseSql(oracle, embedding.cosineDistance(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance(d.embedding, ?, COSINE)");
    assertThat(renderSelectClauseSql(oracle, embedding.innerProduct(QUERY_EMBEDDING)))
        .isEqualTo("(vector_distance(d.embedding, ?, DOT) * -1)");
    assertThat(renderSelectClauseSql(oracle, embedding.negativeInnerProduct(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance(d.embedding, ?, DOT)");
    assertThat(renderSelectClauseSql(oracle, embedding.l1Distance(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance(d.embedding, ?, MANHATTAN)");
    assertThat(renderSelectClauseSql(oracle, embedding.dimensionCount()))
        .isEqualTo("vector_dimension_count(d.embedding)");
    assertThat(renderSelectClauseSql(oracle, embedding.l2Norm()))
        .isEqualTo("vector_norm(d.embedding)");
    assertThat(OracleVectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("TO_VECTOR('[1.0,0.0,0.5]')");
  }

  @Test
  void rendersVectorExpressionsAsDB2SqlWithConvertedParameters() {
    var db2 = createVectorOnlyConfiguration(DB2Templates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(db2, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance(d.embedding, vector(?, 3, float32), EUCLIDEAN)");
    assertThat(renderSelectClauseSql(db2, embedding.l1Distance(embedding)))
        .isEqualTo("vector_distance(d.embedding, d.embedding, MANHATTAN)");
    assertThat(renderSelectClauseSql(db2, embedding.l2Norm()))
        .isEqualTo("vector_norm(d.embedding, EUCLIDEAN)");
    assertThat(DB2VectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("vector('[1.0,0.0,0.5]', 3, float32)");
  }

  @Test
  void rendersVectorExpressionsAsSQLServerSql() {
    var sqlServer = createVectorOnlyConfiguration(SQLServer2012Templates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(sqlServer, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("vector_distance('euclidean', d.embedding, ?)");
    assertThat(renderSelectClauseSql(sqlServer, embedding.l2SquaredDistance(QUERY_EMBEDDING)))
        .isEqualTo("square(vector_distance('euclidean', d.embedding, ?))");
    assertThat(renderSelectClauseSql(sqlServer, embedding.innerProduct(QUERY_EMBEDDING)))
        .isEqualTo("(vector_distance('dot', d.embedding, ?) * -1)");
    assertThat(renderSelectClauseSql(sqlServer, embedding.dimensionCount()))
        .isEqualTo("vectorproperty(d.embedding, 'Dimensions')");
    assertThat(SQLServerVectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("cast('[1.0,0.0,0.5]' as vector(3))");
  }

  @Test
  void rendersVectorExpressionsAsMariaDBSql() {
    var mariaDB = createVectorOnlyConfiguration(MariaDBTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(mariaDB, embedding.cosineDistance(QUERY_EMBEDDING)))
        .isEqualTo("vec_distance_cosine(d.embedding, ?)");
    assertThat(renderSelectClauseSql(mariaDB, embedding.l2SquaredDistance(QUERY_EMBEDDING)))
        .isEqualTo("power(vec_distance_euclidean(d.embedding, ?), 2)");
    assertThat(renderSelectClauseSql(mariaDB, embedding.dimensionCount()))
        .isEqualTo("(length(d.embedding) div 4)");
    assertThat(MariaDBVectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("vec_fromtext('[1.0,0.0,0.5]')");
  }

  @Test
  void rendersVectorExpressionsAsDuckDBSqlWithCastParameters() {
    var duckDB = createVectorOnlyConfiguration(DuckDBTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(duckDB, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("array_distance(d.embedding, cast(cast(? as float[]) as float[3]))");
    assertThat(renderSelectClauseSql(duckDB, embedding.l2SquaredDistance(QUERY_EMBEDDING)))
        .isEqualTo("power(array_distance(d.embedding, cast(cast(? as float[]) as float[3])), 2)");
    assertThat(renderSelectClauseSql(duckDB, embedding.cosineDistance(QUERY_EMBEDDING)))
        .isEqualTo("array_cosine_distance(d.embedding, cast(cast(? as float[]) as float[3]))");
    assertThat(renderSelectClauseSql(duckDB, embedding.innerProduct(embedding)))
        .isEqualTo("array_inner_product(d.embedding, d.embedding)");
    assertThat(renderSelectClauseSql(duckDB, embedding.negativeInnerProduct(embedding)))
        .isEqualTo("array_negative_inner_product(d.embedding, d.embedding)");
    assertThat(renderSelectClauseSql(duckDB, embedding.dimensionCount()))
        .isEqualTo("array_length(d.embedding)");
    assertThat(renderSelectClauseSql(duckDB, embedding.l2Norm()))
        .isEqualTo("sqrt(array_inner_product(d.embedding, d.embedding))");
    assertThat(DuckDBVectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("cast([1.0,0.0,0.5] as float[3])");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> renderSelectClauseSql(duckDB, embedding.l1Distance(QUERY_EMBEDDING)))
        .withMessageStartingWith("No pattern found for L1_DISTANCE");
  }

  @Test
  void rendersVectorExpressionsAsMySQLSqlAndRejectsDistances() {
    var mySQL = createVectorOnlyConfiguration(MySQLTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(mySQL, embedding.dimensionCount()))
        .isEqualTo("vector_dim(d.embedding)");
    assertThat(MySQLVectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("string_to_vector('[1.0,0.0,0.5]')");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> renderSelectClauseSql(mySQL, embedding.l2Distance(embedding)))
        .withMessageStartingWith("No pattern found for L2_DISTANCE");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> renderSelectClauseSql(mySQL, embedding.cosineDistance(QUERY_EMBEDDING)))
        .withMessageStartingWith("No pattern found for COSINE_DISTANCE");
  }

  @Test
  void rendersVectorExpressionsAsSingleStoreSql() {
    var singleStore = createVectorOnlyConfiguration(SingleStoreTemplates.builder());
    var embedding = document.embedding;

    assertThat(renderSelectClauseSql(singleStore, embedding.l2Distance(QUERY_EMBEDDING)))
        .isEqualTo("euclidean_distance(d.embedding, (? :> vector(3)))");
    assertThat(renderSelectClauseSql(singleStore, embedding.l2SquaredDistance(embedding)))
        .isEqualTo("power(euclidean_distance(d.embedding, d.embedding), 2)");
    assertThat(renderSelectClauseSql(singleStore, embedding.cosineDistance(QUERY_EMBEDDING)))
        .isEqualTo(
            "(1 - dot_product(d.embedding, (? :> vector(3))) / sqrt(dot_product(d.embedding,"
                + " d.embedding) * dot_product((? :> vector(3)), (? :> vector(3)))))");
    assertThat(renderSelectClauseSql(singleStore, embedding.innerProduct(QUERY_EMBEDDING)))
        .isEqualTo("dot_product(d.embedding, (? :> vector(3)))");
    assertThat(renderSelectClauseSql(singleStore, embedding.negativeInnerProduct(QUERY_EMBEDDING)))
        .isEqualTo("(dot_product(d.embedding, (? :> vector(3))) * -1)");
    assertThat(renderSelectClauseSql(singleStore, embedding.dimensionCount()))
        .isEqualTo("vector_num_elements(d.embedding)");
    assertThat(renderSelectClauseSql(singleStore, embedding.l2Norm()))
        .isEqualTo("sqrt(dot_product(d.embedding, d.embedding))");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> renderSelectClauseSql(singleStore, embedding.l1Distance(QUERY_EMBEDDING)))
        .withMessageStartingWith("No pattern found for L1_DISTANCE");
    assertThat(SingleStoreVectorType.DEFAULT.getLiteral(QUERY_EMBEDDING))
        .isEqualTo("('[1.0,0.0,0.5]' :> vector(3))");
  }

  @Test
  void parseVectorText() {
    assertThat(VectorText.parse("[1,-2.5, 3e-2]")).containsExactly(1f, -2.5f, 0.03f);
    assertThat(VectorText.parse("[]")).isEmpty();
  }

  private static String renderSelectClauseSql(
      Configuration configuration, NumberExpression<?> expression) {
    var sql = new SQLQuery<Void>(configuration).select(expression).from(document).getSQL().getSQL();
    return sql.substring("select ".length(), sql.indexOf("\nfrom"));
  }
}
