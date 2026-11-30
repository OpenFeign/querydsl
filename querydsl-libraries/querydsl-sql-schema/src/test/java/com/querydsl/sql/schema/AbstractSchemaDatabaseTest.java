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

import static com.querydsl.sql.schema.QCategory.category;
import static com.querydsl.sql.schema.QCustomer.customer;
import static com.querydsl.sql.schema.QLegacyAccount.legacyAccount;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.querydsl.core.QueryException;
import com.querydsl.sql.Configuration;
import com.querydsl.sql.RelationalPath;
import com.querydsl.sql.SQLQueryFactory;
import com.querydsl.sql.schema.QOrder.OrderRow;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class AbstractSchemaDatabaseTest {

  private final QPayment payment = new QPayment("p");

  private QOrder order;

  private Connection connection;

  private SQLQueryFactory queryFactory;

  protected abstract Connection connect() throws SQLException;

  protected abstract DdlDialect getDialect();

  protected boolean supportsCascadingDeletes() {
    return true;
  }

  protected boolean supportsGeneratedKeys() {
    return true;
  }

  protected boolean supportsMetadataChecks() {
    return true;
  }

  protected boolean supportsRowProjection() {
    return true;
  }

  protected boolean supportsSelfReferencingActions() {
    return supportsCascadingDeletes();
  }

  protected List<RelationalPath<?>> getTablesUnderTest() {
    return supportsSelfReferencingActions()
        ? List.of(customer, order, category, legacyAccount, payment)
        : List.of(customer, order, legacyAccount, payment);
  }

  @BeforeAll
  void connectAndRecreateSchema() throws SQLException {
    order = supportsCascadingDeletes() ? QOrder.order : new QOrder("o", false);
    connection = connect();
    var ddl = DdlGenerator.of(getDialect());
    for (String sql : ddl.dropStatements(getTablesUnderTest())) {
      try (var statement = connection.createStatement()) {
        statement.execute(sql);
      } catch (SQLException e) {
        assertThat(sql).startsWith("drop table");
      }
    }
    executeDdlStatements(ddl.createStatements(getTablesUnderTest()));
    queryFactory =
        new SQLQueryFactory(
            new Configuration(getDialect().getDefaultTemplates()), () -> connection);
  }

  @AfterAll
  void dropSchemaAndDisconnect() throws SQLException {
    executeDdlStatements(DdlGenerator.of(getDialect()).dropStatements(getTablesUnderTest()));
    connection.close();
  }

  @BeforeEach
  void deleteOrdersAndCustomers() {
    queryFactory.delete(order).execute();
    queryFactory.delete(customer).execute();
  }

  @Test
  void insertFillsIdentityAndDefaultsIntoOrderRow() {
    assumeTrue(supportsRowProjection());
    var customerId = insertCustomer("Ann", "ann@example.com");
    queryFactory
        .insert(order)
        .set(order.customerId, customerId)
        .set(order.total, new BigDecimal("12.50"))
        .execute();

    List<OrderRow> rows = queryFactory.selectFrom(order).fetch();

    assertThat(rows)
        .singleElement()
        .satisfies(
            row -> {
              assertThat(row.id()).isNotNull();
              assertThat(row.customerId()).isEqualTo(customerId);
              assertThat(row.status()).isEqualTo("NEW");
              assertThat(row.total()).isEqualByComparingTo("12.50");
              assertThat(row.createdAt()).isNotNull();
            });
  }

  @Test
  void joinThroughForeignKey() {
    var customerId = insertCustomer("Bob", null);
    queryFactory
        .insert(order)
        .set(order.customerId, customerId)
        .set(order.total, BigDecimal.ONE)
        .execute();

    var names =
        queryFactory
            .select(customer.name)
            .from(order)
            .join(customer)
            .on(order.customerFk.on(customer))
            .fetch();

    assertThat(names).containsExactly("Bob");
  }

  @Test
  void checkConstraintRejectsNegativeTotal() {
    var customerId = insertCustomer("Cid", null);

    assertThatThrownBy(
            () ->
                queryFactory
                    .insert(order)
                    .set(order.customerId, customerId)
                    .set(order.total, new BigDecimal("-1"))
                    .execute())
        .isInstanceOf(QueryException.class);
  }

  @Test
  void uniqueColumnRejectsDuplicates() {
    insertCustomer("Dee", "dee@example.com");

    assertThatThrownBy(() -> insertCustomer("Dee", "dee@example.com"))
        .isInstanceOf(QueryException.class);
  }

  @Test
  void deleteCascadesToOrders() {
    assumeTrue(supportsCascadingDeletes());
    var customerId = insertCustomer("Eve", null);
    queryFactory
        .insert(order)
        .set(order.customerId, customerId)
        .set(order.total, BigDecimal.TEN)
        .execute();

    queryFactory.delete(customer).where(customer.id.eq(customerId)).execute();

    assertThat(queryFactory.select(order.id).from(order).fetch()).isEmpty();
  }

  @Test
  void metadataMatchesDeclaration() throws SQLException {
    assumeTrue(supportsMetadataChecks());
    var metaData = connection.getMetaData();

    assertThat(readNotNullColumns(metaData, "ddl_orders"))
        .containsExactlyInAnyOrder("created_at", "customer_id", "id", "status", "total");
    assertThat(readIndexNames(metaData, "ddl_orders")).contains("ix_ddl_orders_customer");
    assumeTrue(supportsCascadingDeletes());
    assertThat(readForeignKeyDeleteRules(metaData, "ddl_orders"))
        .containsExactly(DatabaseMetaData.importedKeyCascade);
    assumeTrue(supportsSelfReferencingActions());
    assertThat(readForeignKeyDeleteRules(metaData, "ddl_category"))
        .containsExactly(DatabaseMetaData.importedKeySetNull);
  }

  private Long insertCustomer(String name, String email) {
    var insert = queryFactory.insert(customer).set(customer.name, name).set(customer.email, email);
    if (supportsGeneratedKeys()) {
      return insert.executeWithKey(customer.id);
    }
    insert.execute();
    return queryFactory.select(customer.id.max()).from(customer).fetchOne();
  }

  private void executeDdlStatements(List<String> statements) throws SQLException {
    try (var statement = connection.createStatement()) {
      for (String sql : statements) {
        statement.execute(sql);
      }
    }
  }

  protected String toMetadataTableName(String name) {
    return name;
  }

  private List<String> readNotNullColumns(DatabaseMetaData metaData, String table)
      throws SQLException {
    List<String> notNull = new ArrayList<>();
    try (var columns = metaData.getColumns(null, null, toMetadataTableName(table), null)) {
      while (columns.next()) {
        if (columns.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls) {
          notNull.add(columns.getString("COLUMN_NAME").toLowerCase(Locale.ROOT));
        }
      }
    }
    return notNull;
  }

  private List<Integer> readForeignKeyDeleteRules(DatabaseMetaData metaData, String table)
      throws SQLException {
    List<Integer> rules = new ArrayList<>();
    try (var keys =
        metaData.getImportedKeys(connection.getCatalog(), null, toMetadataTableName(table))) {
      while (keys.next()) {
        rules.add(keys.getInt("DELETE_RULE"));
      }
    }
    return rules;
  }

  private List<String> readIndexNames(DatabaseMetaData metaData, String table) throws SQLException {
    List<String> names = new ArrayList<>();
    try (var indexes =
        metaData.getIndexInfo(
            connection.getCatalog(), null, toMetadataTableName(table), false, false)) {
      while (indexes.next()) {
        var name = indexes.getString("INDEX_NAME");
        if (name != null) {
          names.add(name.toLowerCase(Locale.ROOT));
        }
      }
    }
    return names;
  }
}
