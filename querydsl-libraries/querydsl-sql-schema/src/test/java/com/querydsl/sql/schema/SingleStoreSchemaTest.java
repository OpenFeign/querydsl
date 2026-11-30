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
package com.querydsl.sql.schema;

import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.SQLQueryFactory;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.SingleStore")
class SingleStoreSchemaTest {

  static class QItem extends Table<Tuple> {

    static final QItem item = new QItem();

    final NumberPath<Long> id = bigint("id", c -> c.identity());

    final StringPath name = varchar("name", 100, c -> c.notNull());

    final NumberPath<Integer> qty = integer("qty", c -> c.notNull().defaultValue(0));

    final NumberPath<BigDecimal> price = decimal("price", 10, 2);

    final DateTimePath<LocalDateTime> createdAt =
        timestamp("created_at", c -> c.defaultExpression(DateTimeExpression.currentTimestamp()));

    final PrimaryKey<Tuple> pk = primaryKey("pk_ddl_item", id);

    QItem() {
      super(Tuple.class, "i", null, "ddl_item");
      index("ix_ddl_item_name", name);
    }
  }

  private static Connection connect() throws SQLException {
    try (var root =
            DriverManager.getConnection("jdbc:singlestore://localhost:3308/", "root", "querydsl");
        var statement = root.createStatement()) {
      statement.execute("create database if not exists querydsl");
    }
    return DriverManager.getConnection(
        "jdbc:singlestore://localhost:3308/querydsl", "root", "querydsl");
  }

  @Test
  void createsQueryableTable() throws SQLException {
    var ddl = DdlGenerator.of(DdlDialect.SINGLESTORE);
    var item = QItem.item;
    try (var connection = connect();
        var statement = connection.createStatement()) {
      for (String sql : ddl.dropStatements(item)) {
        statement.execute(sql);
      }
      for (String sql : ddl.createStatements(item)) {
        statement.execute(sql);
      }
      try {
        var queryFactory =
            new SQLQueryFactory(
                new Configuration(DdlDialect.SINGLESTORE.getDefaultTemplates()), () -> connection);
        var id =
            queryFactory
                .insert(item)
                .set(item.name, "pen")
                .set(item.price, new BigDecimal("1.50"))
                .executeWithKey(item.id);

        var row =
            queryFactory
                .select(item.name, item.qty, item.price, item.createdAt)
                .from(item)
                .where(item.id.eq(id))
                .fetchOne();

        assertThat(row.get(item.name)).isEqualTo("pen");
        assertThat(row.get(item.qty)).isZero();
        assertThat(row.get(item.price)).isEqualByComparingTo("1.50");
        assertThat(row.get(item.createdAt)).isNotNull();
        List<String> indexes = new ArrayList<>();
        try (var rs =
            connection
                .getMetaData()
                .getIndexInfo(connection.getCatalog(), null, "ddl_item", false, false)) {
          while (rs.next()) {
            indexes.add(String.valueOf(rs.getString("INDEX_NAME")).toLowerCase(Locale.ROOT));
          }
        }
        assertThat(indexes).contains("ix_ddl_item_name");
      } finally {
        for (String sql : ddl.dropStatements(item)) {
          statement.execute(sql);
        }
      }
    }
  }
}
