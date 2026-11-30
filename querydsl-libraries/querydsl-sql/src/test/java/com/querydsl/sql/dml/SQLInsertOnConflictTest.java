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

import static com.querydsl.sql.SQLExpressions.excluded;
import static com.querydsl.sql.SQLExpressions.select;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.QueryFlag.Position;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.H2Templates;
import com.querydsl.sql.MySQLTemplates;
import com.querydsl.sql.PostgreSQLTemplates;
import com.querydsl.sql.SQLTemplates;
import com.querydsl.sql.SQLiteTemplates;
import com.querydsl.sql.domain.QSurvey;
import java.sql.Connection;
import java.util.List;
import org.junit.jupiter.api.Test;

class SQLInsertOnConflictTest {

  private final QSurvey survey = QSurvey.survey;

  private SQLInsertClause insert(SQLTemplates templates) {
    return insert(new Configuration(templates));
  }

  private SQLInsertClause insert(Configuration configuration) {
    return new SQLInsertClause((Connection) null, configuration, survey)
        .set(survey.id, 1)
        .set(survey.name, "Hello");
  }

  @Test
  void doNothingWithTarget() {
    var insert = insert(new PostgreSQLTemplates()).onConflict(survey.id).doNothing();

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict (ID) do nothing\
            """);
  }

  @Test
  void doNothingWithoutTarget() {
    var insert = insert(new SQLiteTemplates()).onConflict().doNothing();

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict do nothing\
            """);
  }

  @Test
  void onConstraint() {
    var insert = insert(new PostgreSQLTemplates()).onConflictOnConstraint("survey_pk").doNothing();

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict on constraint survey_pk do nothing\
            """);
  }

  @Test
  void doUpdate() {
    var sql =
        insert(new PostgreSQLTemplates())
            .onConflict(survey.id)
            .doUpdate()
            .set(survey.name, excluded(survey.name))
            .set(survey.name2, "updated")
            .where(survey.name.ne(excluded(survey.name)))
            .getSQL()
            .getFirst();

    assertThat(sql.getSQL())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict (ID) do update
            set NAME = excluded.NAME, NAME2 = ?
            where SURVEY.NAME != excluded.NAME\
            """);
    assertThat(sql.getNullFriendlyBindings()).containsExactly(1, "Hello", "updated");
  }

  @Test
  void doUpdateWithExistingRowReference() {
    var insert =
        insert(new SQLiteTemplates())
            .onConflict(survey.id)
            .doUpdate()
            .set(survey.id, survey.id.add(excluded(survey.id)))
            .setNull(survey.name2);

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict (ID) do update
            set ID = SURVEY.ID + excluded.ID, NAME2 = ?\
            """);
  }

  @Test
  void setExcluded() {
    var insert =
        insert(new PostgreSQLTemplates())
            .onConflict(survey.id)
            .doUpdate()
            .setExcluded(survey.name, survey.name2);

    assertThat(insert.toString())
        .endsWith("on conflict (ID) do update\nset NAME = excluded.NAME, NAME2 = excluded.NAME2");
  }

  @Test
  void partialIndexTarget() {
    var sql =
        insert(new PostgreSQLTemplates())
            .onConflict(survey.name)
            .where(survey.name2.eq("active"))
            .doUpdate()
            .set(survey.name2, excluded(survey.name2))
            .getSQL()
            .getFirst();

    assertThat(sql.getSQL())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict (NAME)
            where NAME2 = 'active' do update
            set NAME2 = excluded.NAME2\
            """);
    assertThat(sql.getNullFriendlyBindings()).containsExactly(1, "Hello");
  }

  @Test
  void quotedIdentifiers() {
    var insert =
        insert(PostgreSQLTemplates.builder().quote().build())
            .onConflict(survey.id)
            .doUpdate()
            .set(survey.name, excluded(survey.name));

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into "SURVEY" ("ID", "NAME")
            values (?, ?)
            on conflict ("ID") do update
            set "NAME" = "excluded"."NAME"\
            """);
  }

  @Test
  void columnOverride() {
    var configuration = new Configuration(new PostgreSQLTemplates());
    configuration.registerColumnOverride("PUBLIC", "SURVEY", "NAME", "TITLE");
    var insert =
        insert(configuration)
            .onConflict(survey.id)
            .doUpdate()
            .set(survey.name, excluded(survey.name));

    assertThat(insert.toString())
        .endsWith("on conflict (ID) do update\nset TITLE = excluded.TITLE");
  }

  @Test
  void literals() {
    var configuration = new Configuration(new PostgreSQLTemplates());
    configuration.setUseLiterals(true);
    var insert =
        insert(configuration)
            .onConflict(survey.id)
            .doUpdate()
            .set(survey.name2, "updated")
            .where(survey.name2.ne("locked"));

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into SURVEY (ID, NAME)
            values (1, 'Hello')
            on conflict (ID) do update
            set NAME2 = 'updated'
            where SURVEY.NAME2 != 'locked'\
            """);
  }

  @Test
  void bulkInsert() {
    var insert = new SQLInsertClause(null, new PostgreSQLTemplates(), survey);
    insert.set(survey.id, 1).addBatch();
    insert.set(survey.id, 2).addBatch();
    insert.setBatchToBulk(true);
    insert.onConflict(survey.id).doNothing();

    assertThat(insert.getSQL().getFirst().getSQL())
        .isEqualTo(
            """
            insert into SURVEY (ID)
            values (?), (?)
            on conflict (ID) do nothing\
            """);
  }

  @Test
  void batches() {
    var insert = new SQLInsertClause(null, new SQLiteTemplates(), survey);
    insert.onConflict(survey.id).doUpdate().setExcluded(survey.name).end();
    insert.set(survey.id, 1).set(survey.name, "a").addBatch();
    insert.set(survey.id, 2).set(survey.name, "b").addBatch();

    List<String> statements = insert.getSQL().stream().map(s -> s.getSQL()).toList();
    assertThat(statements)
        .containsExactly(
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict (ID) do update
            set NAME = excluded.NAME\
            """,
            """
            insert into SURVEY (ID, NAME)
            values (?, ?)
            on conflict (ID) do update
            set NAME = excluded.NAME\
            """);
  }

  @Test
  void subQuery() {
    var other = new QSurvey("other");
    var insert =
        new SQLInsertClause(null, new SQLiteTemplates(), survey)
            .columns(survey.id, survey.name)
            .select(select(other.id, other.name).from(other).where(Expressions.TRUE.isTrue()))
            .onConflict(survey.id)
            .doNothing();

    assertThat(insert.toString()).endsWith("\non conflict (ID) do nothing");
  }

  @Test
  void endFlagsFollowOnConflict() {
    var insert = insert(new PostgreSQLTemplates()).onConflict(survey.id).doNothing();
    insert.addFlag(Position.END, " returning ID");

    assertThat(insert.toString()).endsWith("on conflict (ID) do nothing returning ID");
  }

  @Test
  void doNothingAfterDoUpdateDropsUpdates() {
    var onConflict = insert(new PostgreSQLTemplates()).onConflict(survey.id);
    onConflict.doUpdate().set(survey.name, excluded(survey.name));
    var insert = onConflict.doNothing();

    assertThat(insert.toString()).endsWith("on conflict (ID) do nothing");
  }

  @Test
  void unsupportedDialect() {
    for (SQLTemplates templates : List.of(new H2Templates(), new MySQLTemplates())) {
      var insert = insert(templates).onConflict(survey.id).doNothing();

      assertThatThrownBy(insert::getSQL)
          .isInstanceOf(UnsupportedOperationException.class)
          .hasMessage("ON CONFLICT is not supported by " + templates.getClass().getSimpleName());
    }
  }

  @Test
  void onConstraintUnsupportedBySQLite() {
    var insert = insert(new SQLiteTemplates()).onConflictOnConstraint("survey_pk").doNothing();

    assertThatThrownBy(insert::toString)
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessage("ON CONFLICT ON CONSTRAINT is not supported by SQLiteTemplates");
  }

  @Test
  void doUpdateRequiresSet() {
    var update = insert(new PostgreSQLTemplates()).onConflict(survey.id).doUpdate();

    assertThatThrownBy(update::toString)
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("ON CONFLICT DO UPDATE requires at least one set(...)");
  }

  @Test
  void constraintRejectsIndexPredicate() {
    var onConflict = insert(new PostgreSQLTemplates()).onConflictOnConstraint("survey_pk");

    assertThatThrownBy(() -> onConflict.where(survey.name.isNotNull()))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void excludedRequiresTableColumn() {
    assertThatThrownBy(() -> excluded(Expressions.stringPath("name")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void capabilityFlags() {
    assertThat(new PostgreSQLTemplates().isOnConflictSupported()).isTrue();
    assertThat(new PostgreSQLTemplates().isOnConflictOnConstraintSupported()).isTrue();
    assertThat(new SQLiteTemplates().isOnConflictSupported()).isTrue();
    assertThat(new SQLiteTemplates().isOnConflictOnConstraintSupported()).isFalse();
    assertThat(SQLTemplates.DEFAULT.isOnConflictSupported()).isFalse();
  }
}
