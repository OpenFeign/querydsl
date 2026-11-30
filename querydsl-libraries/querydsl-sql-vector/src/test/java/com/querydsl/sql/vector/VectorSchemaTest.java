/*
 * Copyright 2015, The Querydsl Team (http://www.querydsl.com/team)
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
package com.querydsl.sql.vector;

import static com.querydsl.sql.vector.QEmbedding.embedding;
import static com.querydsl.sql.vector.QEmbedding.unindexed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.Tuple;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLQuery;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import com.querydsl.sql.schema.PortableSqlType;
import com.querydsl.sql.schema.Table;
import com.querydsl.sql.schema.UnsupportedDdlException;
import com.querydsl.vector.VectorPath;
import java.util.List;
import org.junit.jupiter.api.Test;

class VectorSchemaTest {

  @Test
  void rendersHnswIndexOnPostgreSQL() {
    assertThat(DdlGenerator.of(DdlDialect.POSTGRESQL).createStatements(embedding))
        .containsExactly(
            """
            create table ddl_embedding (
              id bigint not null,
              vector vector(3) not null,
              constraint pk_ddl_embedding primary key (id)
            )""",
            "create index ix_ddl_embedding_vector on ddl_embedding using hnsw (vector"
                + " vector_cosine_ops)");
  }

  @Test
  void rendersVectorIndexOnMariaDB() {
    assertThat(DdlGenerator.of(DdlDialect.MARIADB).createStatements(embedding))
        .last()
        .isEqualTo(
            "create vector index ix_ddl_embedding_vector on ddl_embedding (`vector`)"
                + " distance=cosine");
  }

  @Test
  void mysqlHasVectorColumnsButNoVectorIndex() {
    assertThat(DdlGenerator.of(DdlDialect.MYSQL).createStatements(unindexed))
        .singleElement()
        .asString()
        .contains("vector vector(3) not null");
    assertThatThrownBy(() -> DdlGenerator.of(DdlDialect.MYSQL).createStatements(embedding))
        .isInstanceOf(UnsupportedDdlException.class)
        .hasMessage("MYSQL does not support vector indexes");
  }

  @Test
  void duckdbUsesFixedSizeArrays() {
    assertThat(VectorColumnTypes.vector(3).getDdlTypeName(DdlDialect.DUCKDB)).isEqualTo("float[3]");
  }

  @Test
  void innerProductIndexIsPostgreSQLOnly() {
    var table =
        new Table<Tuple>(Tuple.class, "t", null, "t") {
          final VectorPath vector = column("vector", VectorColumnTypes.vector(2));

          {
            index("ix_t", List.of(vector), index -> index.using(VectorIndexMethod.INNER_PRODUCT));
          }
        };

    assertThat(DdlGenerator.of(DdlDialect.POSTGRESQL).createStatements(table))
        .last()
        .isEqualTo("create index ix_t on t using hnsw (vector vector_ip_ops)");
    assertThatThrownBy(() -> DdlGenerator.of(DdlDialect.MARIADB).createStatements(table))
        .isInstanceOf(UnsupportedDdlException.class)
        .hasMessage("MARIADB does not support inner product vector indexes");
  }

  @Test
  void declaredVectorColumnIsQueryable() {
    var query =
        new SQLQuery<Void>(new Configuration(PostgreSQLTemplates.DEFAULT))
            .select(embedding.vector)
            .from(embedding)
            .where(embedding.id.eq(1L));

    assertThat(query.getSQL().getSQL())
        .isEqualTo("select e.vector\nfrom ddl_embedding e\nwhere e.id = ?");
  }

  @Test
  void unknownDialectFailsFast() {
    var other =
        new DdlDialect() {
          @Override
          public String getName() {
            return "OTHER";
          }

          @Override
          public SQLTemplates getDefaultTemplates() {
            return PostgreSQLTemplates.DEFAULT;
          }

          @Override
          public String renderTypeName(PortableSqlType type, int size, int digits) {
            return "int";
          }

          @Override
          public String appendIdentityClause(String typeName) {
            return typeName;
          }
        };

    assertThatThrownBy(() -> VectorColumnTypes.vector(3).getDdlTypeName(other))
        .isInstanceOf(UnsupportedDdlException.class)
        .hasMessage("OTHER does not support vector columns");
  }
}
