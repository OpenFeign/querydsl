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
package com.querydsl.sql.dml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.Projections;
import com.querydsl.sql.CUBRIDTemplates;
import com.querydsl.sql.DB2Templates;
import com.querydsl.sql.DMLType;
import com.querydsl.sql.DerbyTemplates;
import com.querydsl.sql.FirebirdTemplates;
import com.querydsl.sql.H2Templates;
import com.querydsl.sql.HSQLDBTemplates;
import com.querydsl.sql.MariaDBTemplates;
import com.querydsl.sql.MySQLTemplates;
import com.querydsl.sql.OracleTemplates;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLQuery;
import com.querydsl.sql.SQLServer2005Templates;
import com.querydsl.sql.SQLServer2012Templates;
import com.querydsl.sql.SQLServerTemplates;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SQLiteTemplates;
import com.querydsl.sql.Survey;
import com.querydsl.sql.TeradataTemplates;
import com.querydsl.sql.TursoTemplates;
import com.querydsl.sql.domain.IdName;
import com.querydsl.sql.domain.QSurvey;
import java.util.List;
import org.junit.jupiter.api.Test;

class SQLReturningTest {

  private final QSurvey survey = new QSurvey("s");

  private SQLInsertClause insert(SQLTemplates templates) {
    return new SQLInsertClause(null, templates, survey).set(survey.id, 1).set(survey.name, "a");
  }

  private SQLUpdateClause update(SQLTemplates templates) {
    return new SQLUpdateClause(null, templates, survey)
        .set(survey.name, "b")
        .where(survey.id.eq(1));
  }

  private SQLDeleteClause delete(SQLTemplates templates) {
    return new SQLDeleteClause(null, templates, survey).where(survey.id.eq(1));
  }

  @Test
  void postgresql() {
    var templates = new PostgreSQLTemplates(true);
    assertThat(insert(templates).returning(survey.id, survey.name).toString())
        .isEqualTo(
            """
            insert into "SURVEY" ("ID", "NAME")
            values (?, ?)
            returning "ID", "NAME\"\
            """);
    assertThat(update(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            update "SURVEY"
            set "NAME" = ?
            where "SURVEY"."ID" = ?
            returning "ID\"\
            """);
    assertThat(delete(templates).returning(survey.name).toString())
        .isEqualTo(
            """
            delete from "SURVEY"
            where "SURVEY"."ID" = ?
            returning "NAME\"\
            """);
  }

  @Test
  void postgresql_after_end_flags() {
    var clause = insert(new PostgreSQLTemplates()).addFlag(Position.END, " on conflict do nothing");
    assertThat(clause.returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?) on conflict do nothing
            returning ID\
            """);
  }

  @Test
  void sqlite() {
    var templates = new SQLiteTemplates();
    assertThat(insert(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            returning ID\
            """);
    assertThat(update(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            update SURVEY
            set NAME = ?
            where SURVEY.ID = ?
            returning ID\
            """);
    assertThat(delete(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            delete from SURVEY
            where SURVEY.ID = ?
            returning ID\
            """);
  }

  @Test
  void mariadb() {
    var templates = new MariaDBTemplates();
    assertThat(insert(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            returning ID\
            """);
    assertThat(delete(templates).limit(1).returning(survey.id).toString())
        .isEqualTo(
            """
            delete from SURVEY
            where SURVEY.ID = ?
            limit ?
            returning ID\
            """);
    assertUnsupported(() -> update(templates).returning(survey.id).toString(), DMLType.UPDATE);
  }

  @Test
  void firebird() {
    var templates = new FirebirdTemplates();
    assertThat(insert(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            returning ID\
            """);
    assertThat(update(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            update SURVEY
            set NAME = ?
            where SURVEY.ID = ?
            returning ID\
            """);
    assertThat(delete(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            delete from SURVEY
            where SURVEY.ID = ?
            returning ID\
            """);
  }

  @Test
  void h2() {
    var templates = new H2Templates();
    assertThat(insert(templates).returning(survey.id, survey.name).toString())
        .isEqualTo(
            """
            select ID, NAME
            from final table (insert into SURVEY (ID, NAME)
            values (?, ?))\
            """);
    assertThat(update(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            select ID
            from final table (update SURVEY
            set NAME = ?
            where SURVEY.ID = ?)\
            """);
    assertThat(delete(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            select ID
            from old table (delete from SURVEY
            where SURVEY.ID = ?)\
            """);
  }

  @Test
  void db2() {
    var templates = new DB2Templates();
    assertThat(insert(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            select ID
            from final table (insert into SURVEY (ID, NAME)
            values (?, ?))\
            """);
    assertThat(update(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            select ID
            from final table (update SURVEY
            set NAME = ?
            where SURVEY.ID = ?)\
            """);
    assertThat(delete(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            select ID
            from old table (delete from SURVEY
            where SURVEY.ID = ?)\
            """);
  }

  @Test
  void sqlserver() {
    for (SQLTemplates templates :
        List.of(
            new SQLServerTemplates(), new SQLServer2005Templates(), new SQLServer2012Templates())) {
      assertThat(insert(templates).returning(survey.id, survey.name).toString())
          .isEqualTo(
              """
              insert into SURVEY (ID, NAME)
              output inserted.ID, inserted.NAME
              values (?, ?)\
              """);
      assertThat(update(templates).returning(survey.id).toString())
          .isEqualTo(
              """
              update SURVEY
              set NAME = ?
              output inserted.ID
              where SURVEY.ID = ?\
              """);
      assertThat(delete(templates).returning(survey.id).toString())
          .isEqualTo(
              """
              delete from SURVEY
              output deleted.ID
              where SURVEY.ID = ?\
              """);
    }
  }

  @Test
  void sqlserver_default_values() {
    var clause = new SQLInsertClause(null, new SQLServerTemplates(), survey);
    assertThat(clause.returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY
            output inserted.ID
            default values\
            """);
  }

  @Test
  void unsupported() {
    for (SQLTemplates templates :
        List.of(
            SQLTemplates.DEFAULT,
            new MySQLTemplates(),
            new OracleTemplates(),
            new HSQLDBTemplates(),
            new DerbyTemplates(),
            new CUBRIDTemplates(),
            new TeradataTemplates(),
            new TursoTemplates())) {
      assertUnsupported(() -> insert(templates).returning(survey.id).toString(), DMLType.INSERT);
      assertUnsupported(() -> update(templates).returning(survey.id).toString(), DMLType.UPDATE);
      assertUnsupported(() -> delete(templates).returning(survey.id).toString(), DMLType.DELETE);
    }
  }

  @Test
  void capabilities() {
    var mariadb = new MariaDBTemplates();
    assertThat(mariadb.isReturningSupported(DMLType.INSERT)).isTrue();
    assertThat(mariadb.isReturningSupported(DMLType.DELETE)).isTrue();
    assertThat(mariadb.isReturningSupported(DMLType.UPDATE)).isFalse();
    assertThat(new MySQLTemplates().isReturningSupported(DMLType.INSERT)).isFalse();
    assertThat(new PostgreSQLTemplates().isReturningSupported(DMLType.UPDATE)).isTrue();
  }

  @Test
  void projections() {
    var templates = new PostgreSQLTemplates();
    assertThat(
            insert(templates)
                .returning(Projections.constructor(IdName.class, survey.id, survey.name))
                .toString())
        .endsWith("returning ID, NAME");
    assertThat(insert(templates).returning(Projections.bean(Survey.class, survey.name)).toString())
        .endsWith("returning NAME");
    assertThat(
            insert(templates)
                .returning(survey.id.add(1).as("next"), survey.name.concat("x"))
                .toString())
        .endsWith("returning (ID + ?) as next, NAME || ?");
  }

  @Test
  void bindings_follow_sql_order() {
    var sqlserver =
        insert(new SQLServerTemplates()).returning(survey.name.concat("!")).getSQL().getFirst();
    assertThat(sqlserver.getSQL()).contains("output inserted.NAME + ?");
    assertThat(sqlserver.getNullFriendlyBindings()).containsExactly("!", 1, "a");

    var h2 = update(new H2Templates()).returning(survey.name.concat("!")).getSQL().getFirst();
    assertThat(h2.getNullFriendlyBindings()).containsExactly("!", "b", 1);
  }

  @Test
  void literals() {
    var clause = insert(new PostgreSQLTemplates());
    clause.setUseLiterals(true);
    assertThat(clause.returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (1, 'a')
            returning ID\
            """);
  }

  @Test
  void batch_insert() {
    var clause = new SQLInsertClause(null, new PostgreSQLTemplates(), survey);
    clause.set(survey.id, 1).addBatch();
    clause.set(survey.id, 2).addBatch();
    assertThat(clause.returning(survey.id).getSQL()).hasSize(2);

    clause.setBatchToBulk(true);
    assertThat(clause.returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID)
            values (?), (?)
            returning ID\
            """);
  }

  @Test
  void batch_update_and_delete() {
    var update = new SQLUpdateClause(null, new PostgreSQLTemplates(), survey);
    update.set(survey.name, "a").where(survey.id.eq(1)).addBatch();
    update.set(survey.name, "b").where(survey.id.eq(2)).addBatch();
    var updates = update.returning(survey.id).getSQL();
    assertThat(updates).hasSize(2);
    assertThat(updates.get(1).getNullFriendlyBindings()).containsExactly("b", 2);

    var delete = new SQLDeleteClause(null, new PostgreSQLTemplates(), survey);
    delete.where(survey.id.eq(1)).addBatch();
    delete.where(survey.id.eq(2)).addBatch();
    assertThat(delete.returning(survey.id).toString()).contains(";\n");
  }

  @Test
  void insert_select() {
    var survey2 = new QSurvey("s2");
    var clause =
        new SQLInsertClause(null, new PostgreSQLTemplates(), survey)
            .columns(survey.id, survey.name)
            .select(new SQLQuery<Void>().select(survey2.id, survey2.name).from(survey2));
    assertThat(clause.returning(survey.id).toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            select s2.ID, s2.NAME
            from SURVEY s2
            returning ID\
            """);
  }

  @Test
  void schema_printing() {
    var templates = PostgreSQLTemplates.builder().printSchema().build();
    assertThat(delete(templates).returning(survey.id).toString())
        .isEqualTo(
            """
            delete from PUBLIC.SURVEY
            where SURVEY.ID = ?
            returning ID\
            """);
  }

  @Test
  void single_line() {
    var templates = H2Templates.builder().newLineToSingleSpace().build();
    assertThat(delete(templates).returning(survey.id).toString())
        .isEqualTo("select ID from old table (delete from SURVEY where SURVEY.ID = ?)");
  }

  private void assertUnsupported(Runnable runnable, DMLType type) {
    assertThatThrownBy(runnable::run)
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessageEndingWith("does not support RETURNING for " + type);
  }
}
