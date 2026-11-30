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

import static com.querydsl.sql.schema.QCustomer.customer;
import static com.querydsl.sql.schema.QLegacyAccount.legacyAccount;
import static com.querydsl.sql.schema.QOrder.order;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.ForeignKey;
import com.querydsl.sql.RelationalPathBase;
import com.querydsl.sql.SchemaAndTable;
import java.io.ByteArrayOutputStream;
import java.io.ObjectOutputStream;
import java.sql.Types;
import org.junit.jupiter.api.Test;

class SchemaReaderTest {

  public static class QNoInstance extends Table<Tuple> {

    public final NumberPath<Long> id = bigint("id");

    public QNoInstance(String variable) {
      super(Tuple.class, variable, null, "no_instance");
    }
  }

  static class QHidden extends Table<Tuple> {

    final NumberPath<Long> id = bigint("id");

    QHidden(String variable) {
      super(Tuple.class, variable, null, "hidden");
    }
  }

  static class QDangling extends Table<Tuple> {

    final NumberPath<Long> ref = bigint("ref");

    final ForeignKey<Tuple> fk = foreignKey("fk_dangling", ref, QNoInstance.class, "id");

    QDangling() {
      super(Tuple.class, "dangling", null, "dangling");
    }
  }

  static class QUnreachable extends Table<Tuple> {

    final NumberPath<Long> ref = bigint("ref");

    final ForeignKey<Tuple> fk = foreignKey("fk_unreachable", ref, QHidden.class, "id");

    QUnreachable() {
      super(Tuple.class, "unreachable", null, "unreachable");
    }
  }

  static class QTypo extends Table<Tuple> {

    final NumberPath<Long> ref = bigint("ref");

    final ForeignKey<QCustomer.CustomerRow> fk =
        foreignKey("fk_typo", ref, QCustomer.class, "identifier");

    QTypo() {
      super(Tuple.class, "typo", null, "typo");
    }
  }

  @Test
  void keyedBySchemaAndTable() {
    var schema = SchemaReader.read(customer, order);

    assertThat(schema.getTable(new SchemaAndTable("public", "ddl_orders")))
        .extracting(TableModel::getSchemaAndTable)
        .isEqualTo(order.getSchemaAndTable());
    assertThat(schema.getTables())
        .extracting(TableModel::getSchemaAndTable)
        .containsExactly(customer.getSchemaAndTable(), order.getSchemaAndTable());
  }

  @Test
  void aliasInstancesDescribeTheSameTable() {
    var alias = new QOrder("o2");

    assertThat(alias.getDefinition().getColumns())
        .extracting(ColumnDefinition::getName)
        .containsExactly("id", "customer_id", "status", "total", "created_at");
    assertThat(alias.getDefinition().getColumns())
        .extracting(ColumnDefinition::getProperty)
        .containsExactly("id", "customerId", "status", "total", "createdAt");
    assertThatThrownBy(() -> SchemaReader.read(order, alias))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("Duplicate table");
  }

  @Test
  void columnMetadataFollowsDeclarationOrder() {
    assertThat(order.getColumns())
        .extracting(path -> order.getMetadata(path).getIndex())
        .containsExactly(1, 2, 3, 4, 5);
    assertThat(order.getMetadata(order.total))
        .extracting(ColumnMetadata::getSize, ColumnMetadata::getDigits, ColumnMetadata::isNullable)
        .containsExactly(12, 2, false);
    assertThat(order.getMetadata(order.id).isNullable()).isFalse();
  }

  @Test
  void foreignKeysAreRegisteredForJoins() {
    assertThat(order.getForeignKeys()).containsExactly(order.customerFk);
    assertThat(order.customerFk.getForeignColumns()).containsExactly("id");
  }

  @Test
  void foreignKeyTargetPropertyResolvesToColumnOfClassicQClass() {
    var payment = SchemaReader.read(new QPayment("p")).getTables().get(0);

    assertThat(payment.getForeignKeys())
        .singleElement()
        .satisfies(
            fk -> {
              assertThat(fk.getColumns()).containsExactly("account_ref");
              assertThat(fk.getTarget()).isEqualTo(legacyAccount.getSchemaAndTable());
              assertThat(fk.getTargetColumns()).containsExactly("ACCOUNT_ID");
            });
  }

  @Test
  void foreignKeyTargetWithoutStaticInstanceIsConstructed() {
    var dangling = SchemaReader.read(new QDangling()).getTables().get(0);

    assertThat(dangling.getForeignKeys().get(0).getTarget())
        .isEqualTo(new SchemaAndTable(null, "no_instance"));
  }

  @Test
  void unreachableTargetFailsFast() {
    assertThatThrownBy(() -> SchemaReader.read(new QUnreachable()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "Foreign key fk_unreachable: "
                + QHidden.class.getName()
                + " has neither a public static instance nor a public (String) constructor");
  }

  @Test
  void instanceRejectsNonTables() {
    assertThatThrownBy(() -> SchemaReader.instance(String.class))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("java.lang.String is not a RelationalPath");
    assertThat(SchemaReader.instance(QCustomer.class)).isSameAs(customer);
  }

  @Test
  void unknownTargetPropertyFailsFast() {
    assertThatThrownBy(() -> SchemaReader.read(new QTypo()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "Foreign key fk_typo references unknown property identifier of "
                + QCustomer.class.getName());
  }

  @Test
  void classicQClassWithoutJdbcTypeFailsFast() {
    var untyped =
        new RelationalPathBase<Tuple>(Tuple.class, "u", null, "untyped") {
          final NumberPath<Long> id =
              addMetadata(createNumber("id", Long.class), ColumnMetadata.named("ID"));
        };

    assertThatThrownBy(() -> SchemaReader.read(untyped))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("has no JDBC type");
  }

  @Test
  void classicQClassWithVendorTypeFailsFast() {
    var vendor =
        new RelationalPathBase<Tuple>(Tuple.class, "v", null, "vendor") {
          final NumberPath<Long> id =
              addMetadata(
                  createNumber("id", Long.class), ColumnMetadata.named("ID").ofType(Types.OTHER));
        };

    assertThatThrownBy(() -> SchemaReader.read(vendor))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("without a portable DDL type");
  }

  @Test
  void definitionsAreSerializable() throws Exception {
    var bytes = new ByteArrayOutputStream();
    try (var out = new ObjectOutputStream(bytes)) {
      out.writeObject(SchemaReader.read(customer, order));
    }

    assertThat(bytes.size()).isPositive();
  }
}
