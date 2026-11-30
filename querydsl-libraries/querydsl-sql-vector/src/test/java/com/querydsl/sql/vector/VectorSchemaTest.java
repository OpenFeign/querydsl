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
import com.querydsl.sql.schema.SchemaDdl;
import com.querydsl.sql.schema.StandardType;
import com.querydsl.sql.schema.Table;
import com.querydsl.sql.schema.UnsupportedDdlException;
import com.querydsl.vector.VectorPath;
import org.junit.jupiter.api.Test;

class VectorSchemaTest {

  @Test
  void postgresql() {
    assertThat(SchemaDdl.of(DdlDialect.POSTGRESQL).create(embedding))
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
  void mariadb() {
    assertThat(SchemaDdl.of(DdlDialect.MARIADB).create(embedding))
        .last()
        .isEqualTo(
            "create vector index ix_ddl_embedding_vector on ddl_embedding (`vector`)"
                + " distance=cosine");
  }

  @Test
  void mysqlHasVectorColumnsButNoVectorIndex() {
    assertThat(SchemaDdl.of(DdlDialect.MYSQL).create(unindexed))
        .singleElement()
        .asString()
        .contains("vector vector(3) not null");
    assertThatThrownBy(() -> SchemaDdl.of(DdlDialect.MYSQL).create(embedding))
        .isInstanceOf(UnsupportedDdlException.class)
        .hasMessage("MYSQL does not support vector indexes");
  }

  @Test
  void duckdbUsesFixedSizeArrays() {
    assertThat(VectorColumnTypes.vector(3).ddlType(DdlDialect.DUCKDB)).isEqualTo("float[3]");
  }

  @Test
  void innerProductIndexIsPostgreSQLOnly() {
    var table =
        new Table<Tuple>(Tuple.class, "t", null, "t") {
          final VectorPath vector = column("vector", VectorColumnTypes.vector(2));

          {
            index("ix_t", vector).using(VectorIndexMethod.INNER_PRODUCT);
          }
        };

    assertThat(SchemaDdl.of(DdlDialect.POSTGRESQL).create(table))
        .last()
        .isEqualTo("create index ix_t on t using hnsw (vector vector_ip_ops)");
    assertThatThrownBy(() -> SchemaDdl.of(DdlDialect.MARIADB).create(table))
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
          public String name() {
            return "OTHER";
          }

          @Override
          public SQLTemplates templates() {
            return PostgreSQLTemplates.DEFAULT;
          }

          @Override
          public String typeName(StandardType type, int size, int digits) {
            return "int";
          }

          @Override
          public String identityColumn(String typeName) {
            return typeName;
          }
        };

    assertThatThrownBy(() -> VectorColumnTypes.vector(3).ddlType(other))
        .isInstanceOf(UnsupportedDdlException.class)
        .hasMessage("OTHER does not support vector columns");
  }
}
