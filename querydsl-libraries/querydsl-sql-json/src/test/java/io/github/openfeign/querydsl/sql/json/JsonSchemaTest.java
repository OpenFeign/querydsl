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
package io.github.openfeign.querydsl.sql.json;

import static io.github.openfeign.querydsl.sql.json.QJsonRecord.jsonRecord;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.Configuration;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLQuery;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import org.junit.jupiter.api.Test;

class JsonSchemaTest {

  @Test
  void postgresqlDistinguishesJsonb() {
    assertThat(DdlGenerator.of(DdlDialect.POSTGRESQL).createStatements(jsonRecord))
        .containsExactly(
            """
            create table ddl_json_record (
              id bigint not null,
              data jsonb not null,
              raw json,
              constraint pk_ddl_json_record primary key (id)
            )""");
  }

  @Test
  void mysqlAndMariadbUseJson() {
    var expected =
        """
        create table ddl_json_record (
          id bigint not null,
          data json not null,
          raw json,
          constraint pk_ddl_json_record primary key (id)
        )""";

    assertThat(DdlGenerator.of(DdlDialect.MYSQL).createStatements(jsonRecord))
        .containsExactly(expected);
    assertThat(DdlGenerator.of(DdlDialect.MARIADB).createStatements(jsonRecord))
        .containsExactly(expected);
  }

  @Test
  void embeddedDialects() {
    assertThat(JsonColumnTypes.jsonb().getDdlTypeName(DdlDialect.H2)).isEqualTo("json");
    assertThat(JsonColumnTypes.jsonb().getDdlTypeName(DdlDialect.DUCKDB)).isEqualTo("json");
    assertThat(JsonColumnTypes.json().getDdlTypeName(DdlDialect.SQLITE)).isEqualTo("text");
  }

  @Test
  void declaredJsonColumnIsQueryable() {
    var query =
        new SQLQuery<Void>(new Configuration(PostgreSQLTemplates.DEFAULT))
            .select(jsonRecord.data)
            .from(jsonRecord)
            .where(jsonRecord.id.eq(1L));

    assertThat(query.getSQL().getSQL())
        .isEqualTo("select r.data\nfrom ddl_json_record r\nwhere r.id = ?");
  }
}
