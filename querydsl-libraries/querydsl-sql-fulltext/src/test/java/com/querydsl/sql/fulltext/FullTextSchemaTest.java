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
package com.querydsl.sql.fulltext;

import static com.querydsl.sql.fulltext.QDdlArticle.ddlArticle;
import static com.querydsl.sql.fulltext.QSearchDocument.searchDocument;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import com.querydsl.sql.schema.UnsupportedDdlException;
import org.junit.jupiter.api.Test;

class FullTextSchemaTest {

  @Test
  void postgresqlIndexesTsvectorWithGin() {
    assertThat(DdlGenerator.of(DdlDialect.POSTGRESQL).createStatements(searchDocument))
        .containsExactly(
            """
            create table ddl_search_document (
              id bigint not null,
              body text not null,
              search tsvector,
              constraint pk_ddl_search_document primary key (id)
            )""",
            "create index ix_ddl_search_document_search on ddl_search_document using gin"
                + " (search)");
  }

  @Test
  void mysqlAndMariadbUseFulltextIndexes() {
    var index = "create fulltext index ix_ddl_article_text on ddl_article (title, body)";

    assertThat(DdlGenerator.of(DdlDialect.MYSQL).createStatements(ddlArticle))
        .last()
        .isEqualTo(index);
    assertThat(DdlGenerator.of(DdlDialect.MARIADB).createStatements(ddlArticle))
        .last()
        .isEqualTo(index);
  }

  @Test
  void fullTextStringColumnsKeepTheirPortableType() {
    assertThat(DdlGenerator.of(DdlDialect.MYSQL).createStatements(ddlArticle))
        .first()
        .isEqualTo(
            """
            create table ddl_article (
              id bigint not null,
              title varchar(200) not null,
              body longtext,
              constraint pk_ddl_article primary key (id)
            )""");
    assertThat(ddlArticle.title).isInstanceOf(FullTextStringPath.class);
  }

  @Test
  void tsvectorIsPostgreSQLOnly() {
    assertThatThrownBy(() -> DdlGenerator.of(DdlDialect.MYSQL).createStatements(searchDocument))
        .isInstanceOf(UnsupportedDdlException.class)
        .hasMessage("MYSQL does not support tsvector columns");
  }
}
