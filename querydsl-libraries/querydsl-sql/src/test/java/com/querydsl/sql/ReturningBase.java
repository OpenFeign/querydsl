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
package com.querydsl.sql;

import static com.querydsl.core.Target.MARIADB;
import static com.querydsl.sql.Constants.survey;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.testutil.ExcludeIn;
import com.querydsl.core.types.Projections;
import com.querydsl.sql.domain.IdName;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class ReturningBase extends AbstractBaseTest {

  private void reset() throws SQLException {
    delete(survey).execute();
    insert(survey).values(1, "Hello World", "Hello").execute();
  }

  @BeforeEach
  public void setUp() throws SQLException {
    reset();
  }

  @AfterEach
  public void tearDown() throws SQLException {
    reset();
  }

  @Test
  public void insert_single_column() {
    var ids =
        insert(survey).set(survey.id, 10).set(survey.name, "ten").returning(survey.id).fetch();

    assertThat(ids).containsExactly(10);
  }

  @Test
  public void insert_tuple() {
    var row =
        insert(survey)
            .set(survey.id, 11)
            .set(survey.name, "eleven")
            .returning(survey.id, survey.name, survey.name.upper())
            .fetchOne();

    assertThat(row.get(survey.id)).isEqualTo(11);
    assertThat(row.get(survey.name)).isEqualTo("eleven");
    assertThat(row.get(2, String.class)).isEqualTo("ELEVEN");
  }

  @Test
  public void insert_constructor_projection() {
    var row =
        insert(survey)
            .set(survey.id, 12)
            .set(survey.name, "twelve")
            .returning(Projections.constructor(IdName.class, survey.id, survey.name))
            .fetchOne();

    assertThat(row.getId()).isEqualTo(12);
    assertThat(row.getName()).isEqualTo("twelve");
  }

  @Test
  public void insert_bean_projection() {
    var row =
        insert(survey)
            .set(survey.id, 13)
            .set(survey.name, "thirteen")
            .returning(Projections.bean(Survey.class, survey.name))
            .fetchOne();

    assertThat(row.getName()).isEqualTo("thirteen");
  }

  @Test
  public void insert_batch() {
    var insert = insert(survey);
    insert.set(survey.id, 20).set(survey.name, "a").addBatch();
    insert.set(survey.id, 21).set(survey.name, "b").addBatch();

    assertThat(insert.returning(survey.id).fetch()).containsExactlyInAnyOrder(20, 21);
  }

  @Test
  public void insert_batch_to_bulk() {
    var insert = insert(survey);
    insert.set(survey.id, 22).set(survey.name, "a").addBatch();
    insert.set(survey.id, 23).set(survey.name, "b").addBatch();
    insert.setBatchToBulk(true);

    assertThat(insert.returning(survey.name).fetch()).containsExactlyInAnyOrder("a", "b");
    assertThat(query().from(survey).where(survey.id.in(22, 23)).fetchCount()).isEqualTo(2);
  }

  @Test
  @ExcludeIn(MARIADB)
  public void update() {
    var rows =
        update(survey)
            .set(survey.name, "updated")
            .where(survey.id.eq(1))
            .returning(survey.id, survey.name)
            .fetch();

    assertThat(rows).hasSize(1);
    assertThat(rows.getFirst().get(survey.id)).isEqualTo(1);
    assertThat(rows.getFirst().get(survey.name)).isEqualTo("updated");
  }

  @Test
  @ExcludeIn(MARIADB)
  public void update_multiple_rows() {
    insert(survey).values(2, "Second", "Hello").execute();

    var ids = update(survey).set(survey.name2, "changed").returning(survey.id).fetch();

    assertThat(ids).containsExactlyInAnyOrder(1, 2);
  }

  @Test
  @ExcludeIn(MARIADB)
  public void update_batch() {
    insert(survey).values(2, "Second", "Hello").execute();
    var update = update(survey);
    update.set(survey.name, "one").where(survey.id.eq(1)).addBatch();
    update.set(survey.name, "two").where(survey.id.eq(2)).addBatch();

    assertThat(update.returning(survey.name).fetch()).containsExactly("one", "two");
  }

  @Test
  @ExcludeIn(MARIADB)
  public void update_fetch_one_with_many_rows() {
    insert(survey).values(2, "Second", "Hello").execute();

    var returning = update(survey).set(survey.name2, "changed").returning(survey.id);

    assertThatThrownBy(returning::fetchOne).isInstanceOf(NonUniqueResultException.class);
  }

  @Test
  public void delete() {
    var name = delete(survey).where(survey.id.eq(1)).returning(survey.name).fetchOne();

    assertThat(name).isEqualTo("Hello World");
    assertThat(query().from(survey).fetchCount()).isZero();
  }

  @Test
  public void delete_no_rows() {
    var returning = delete(survey).where(survey.id.eq(-1)).returning(survey.id);

    assertThat(returning.fetch()).isEmpty();
    assertThat(returning.fetchOne()).isNull();
  }

  @Test
  public void delete_batch() {
    insert(survey).values(2, "Second", "Hello").execute();
    var delete = delete(survey);
    delete.where(survey.id.eq(1)).addBatch();
    delete.where(survey.id.eq(2)).addBatch();

    assertThat(delete.returning(survey.id).fetch()).containsExactly(1, 2);
  }
}
