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

import static com.querydsl.core.Target.POSTGRESQL;
import static com.querydsl.sql.SQLExpressions.excluded;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.Tuple;
import com.querydsl.core.testutil.IncludeIn;
import com.querydsl.core.types.PathMetadataFactory;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.dml.SQLInsertClause;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class OnConflictBase extends AbstractBaseTest {

  public static class QUpsertItem extends RelationalPathBase<QUpsertItem> {

    public final NumberPath<Integer> id = createNumber("id", Integer.class);

    public final StringPath code = createString("code");

    public final StringPath name = createString("name");

    public final NumberPath<Integer> active = createNumber("active", Integer.class);

    public final NumberPath<Integer> hits = createNumber("hits", Integer.class);

    public QUpsertItem(String variable) {
      super(QUpsertItem.class, PathMetadataFactory.forVariable(variable), null, "UPSERT_ITEM");
      addMetadata(id, ColumnMetadata.named("ID").ofType(Types.INTEGER));
      addMetadata(code, ColumnMetadata.named("CODE").ofType(Types.VARCHAR));
      addMetadata(name, ColumnMetadata.named("NAME").ofType(Types.VARCHAR));
      addMetadata(active, ColumnMetadata.named("ACTIVE").ofType(Types.INTEGER));
      addMetadata(hits, ColumnMetadata.named("HITS").ofType(Types.INTEGER));
    }
  }

  private final QUpsertItem item = new QUpsertItem("UPSERT_ITEM");

  @BeforeEach
  public void setUp() throws SQLException {
    try (var stmt = connection.createStatement()) {
      stmt.execute("drop table if exists \"UPSERT_ITEM\"");
      stmt.execute(
          """
          create table "UPSERT_ITEM" ("ID" int not null, "CODE" varchar(30), \
          "NAME" varchar(30), "ACTIVE" int, "HITS" int, \
          constraint "UPSERT_ITEM_PK" primary key ("ID"))\
          """);
      stmt.execute(
          """
          create unique index "UPSERT_ITEM_CODE" on "UPSERT_ITEM" ("CODE") \
          where "ACTIVE" = 1\
          """);
    }
    insertItem(1, "a", "first", 1, 1).execute();
  }

  @AfterEach
  public void tearDown() throws SQLException {
    try (var stmt = connection.createStatement()) {
      stmt.execute("drop table if exists \"UPSERT_ITEM\"");
    }
  }

  private SQLInsertClause insertItem(int id, String code, String name, int active, int hits) {
    return insert(item)
        .set(item.id, id)
        .set(item.code, code)
        .set(item.name, name)
        .set(item.active, active)
        .set(item.hits, hits);
  }

  private List<Tuple> rows() {
    return query()
        .from(item)
        .orderBy(item.id.asc())
        .select(item.id, item.code, item.name, item.hits)
        .fetch();
  }

  private Tuple row(int id) {
    return query()
        .from(item)
        .where(item.id.eq(id))
        .select(item.id, item.code, item.name, item.hits)
        .fetchOne();
  }

  @Test
  public void doNothingOnPrimaryKey() {
    var count = insertItem(1, "b", "second", 1, 5).onConflict(item.id).doNothing().execute();

    assertThat(count).isZero();
    assertThat(row(1).get(item.name)).isEqualTo("first");
  }

  @Test
  public void doNothingWithoutTarget() {
    var count = insertItem(1, "b", "second", 1, 5).onConflict().doNothing().execute();

    assertThat(count).isZero();
    assertThat(rows()).hasSize(1);
  }

  @Test
  public void doNothingInsertsWithoutConflict() {
    var count = insertItem(2, "b", "second", 1, 5).onConflict(item.id).doNothing().execute();

    assertThat(count).isEqualTo(1);
    assertThat(rows()).hasSize(2);
  }

  @Test
  public void doUpdateWithExcluded() {
    var count =
        insertItem(1, "b", "second", 1, 5)
            .onConflict(item.id)
            .doUpdate()
            .set(item.name, excluded(item.name))
            .set(item.hits, item.hits.add(excluded(item.hits)))
            .execute();

    assertThat(count).isEqualTo(1);
    var row = row(1);
    assertThat(row.get(item.code)).isEqualTo("a");
    assertThat(row.get(item.name)).isEqualTo("second");
    assertThat(row.get(item.hits)).isEqualTo(6);
  }

  @Test
  public void doUpdateWithConstant() {
    insertItem(1, "b", "second", 1, 5)
        .onConflict(item.id)
        .doUpdate()
        .set(item.name, "constant")
        .execute();

    assertThat(row(1).get(item.name)).isEqualTo("constant");
  }

  @Test
  public void doUpdateWhereSkipsNonMatchingRows() {
    var count =
        insertItem(1, "b", "second", 1, 5)
            .onConflict(item.id)
            .doUpdate()
            .setExcluded(item.name)
            .where(item.hits.gt(excluded(item.hits)))
            .execute();

    assertThat(count).isZero();
    assertThat(row(1).get(item.name)).isEqualTo("first");
  }

  @Test
  public void partialIndexTarget() {
    var count =
        insertItem(2, "a", "second", 1, 5)
            .onConflict(item.code)
            .where(item.active.eq(1))
            .doUpdate()
            .setExcluded(item.name)
            .execute();

    assertThat(count).isEqualTo(1);
    assertThat(rows()).hasSize(1);
    assertThat(row(1).get(item.name)).isEqualTo("second");
  }

  @Test
  public void partialIndexTargetIgnoresInactiveRows() {
    var count =
        insertItem(2, "a", "inactive", 0, 5)
            .onConflict(item.code)
            .where(item.active.eq(1))
            .doNothing()
            .execute();

    assertThat(count).isEqualTo(1);
    assertThat(rows()).hasSize(2);
  }

  @Test
  public void batches() {
    var insert = insert(item);
    insert.onConflict(item.id).doUpdate().setExcluded(item.name, item.hits);
    insert
        .set(item.id, 1)
        .set(item.code, "a")
        .set(item.name, "updated")
        .set(item.active, 1)
        .set(item.hits, 7)
        .addBatch();
    insert
        .set(item.id, 2)
        .set(item.code, "b")
        .set(item.name, "inserted")
        .set(item.active, 1)
        .set(item.hits, 3)
        .addBatch();
    insert.execute();

    assertThat(row(1).get(item.name)).isEqualTo("updated");
    assertThat(row(1).get(item.hits)).isEqualTo(7);
    assertThat(row(2).get(item.name)).isEqualTo("inserted");
  }

  @Test
  @IncludeIn(POSTGRESQL)
  public void onConstraint() {
    var count =
        insertItem(1, "b", "second", 1, 5)
            .onConflictOnConstraint("UPSERT_ITEM_PK")
            .doUpdate()
            .setExcluded(item.name)
            .execute();

    assertThat(count).isEqualTo(1);
    assertThat(row(1).get(item.name)).isEqualTo("second");
  }
}
