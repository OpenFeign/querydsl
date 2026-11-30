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

class QueryTypeSchemaReaderTest {

  public static class QNoInstance extends Table<Tuple> {

    public final NumberPath<Long> id = bigint("id");

    public QNoInstance(String variable) {
      super(Tuple.class, variable, null, "no_instance");
    }
  }

  static class QNotInstantiable extends Table<Tuple> {

    final NumberPath<Long> id = bigint("id");

    QNotInstantiable(String variable) {
      super(Tuple.class, variable, null, "hidden");
    }
  }

  static class QReferencesConstructibleTarget extends Table<Tuple> {

    final NumberPath<Long> ref = bigint("ref");

    final ForeignKey<Tuple> fk = foreignKey("fk_dangling", ref, QNoInstance.class, "id");

    QReferencesConstructibleTarget() {
      super(Tuple.class, "dangling", null, "dangling");
    }
  }

  static class QUnreachable extends Table<Tuple> {

    final NumberPath<Long> ref = bigint("ref");

    final ForeignKey<Tuple> fk = foreignKey("fk_unreachable", ref, QNotInstantiable.class, "id");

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

  static class QColumnNameTarget extends Table<Tuple> {

    final NumberPath<Long> ref = bigint("ref");

    final ForeignKey<QLegacyAccount> fk =
        foreignKey("fk_column_name", ref, QLegacyAccount.class, "ACCOUNT_ID");

    QColumnNameTarget() {
      super(Tuple.class, "column_name", null, "column_name");
    }
  }

  @Test
  void resolvedSchemaIsKeyedBySchemaAndTable() {
    var schema = QueryTypeSchemaReader.read(customer, order);

    assertThat(schema.getTable(new SchemaAndTable("public", "ddl_orders")))
        .extracting(ResolvedTable::schemaAndTable)
        .isEqualTo(order.getSchemaAndTable());
    assertThat(schema.getTables())
        .extracting(ResolvedTable::schemaAndTable)
        .containsExactly(customer.getSchemaAndTable(), order.getSchemaAndTable());
  }

  @Test
  void aliasInstancesAreRejectedAsDuplicateTable() {
    var alias = new QOrder("o2");

    assertThat(alias.getDeclaration().getColumns())
        .containsOnlyKeys("id", "customer_id", "status", "total", "created_at");
    assertThatThrownBy(() -> QueryTypeSchemaReader.read(order, alias))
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
    var payment = QueryTypeSchemaReader.read(new QPayment("p")).getTables().get(0);

    assertThat(payment.foreignKeys())
        .singleElement()
        .satisfies(
            fk -> {
              assertThat(fk.columnNames()).containsExactly("account_ref");
              assertThat(fk.targetTable()).isEqualTo(legacyAccount.getSchemaAndTable());
              assertThat(fk.targetColumnNames()).containsExactly("ACCOUNT_ID");
            });
  }

  @Test
  void foreignKeyTargetMustBeAPropertyName() {
    assertThatThrownBy(() -> QueryTypeSchemaReader.read(new QColumnNameTarget()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "Foreign key fk_column_name references unknown property ACCOUNT_ID of "
                + QLegacyAccount.class.getName());
  }

  @Test
  void foreignKeyTargetWithoutStaticInstanceIsConstructed() {
    var dangling =
        QueryTypeSchemaReader.read(new QReferencesConstructibleTarget()).getTables().get(0);

    assertThat(dangling.foreignKeys().get(0).targetTable())
        .isEqualTo(new SchemaAndTable(null, "no_instance"));
  }

  @Test
  void unreachableTargetFailsFast() {
    assertThatThrownBy(() -> QueryTypeSchemaReader.read(new QUnreachable()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "Foreign key fk_unreachable: "
                + QNotInstantiable.class.getName()
                + " has neither a public static instance nor a public (String) constructor");
  }

  @Test
  void instanceRejectsNonTables() {
    assertThatThrownBy(() -> QueryTypeSchemaReader.instance(String.class))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("java.lang.String is not a RelationalPath");
    assertThat(QueryTypeSchemaReader.instance(QCustomer.class)).isSameAs(customer);
  }

  @Test
  void unknownTargetPropertyFailsFast() {
    assertThatThrownBy(() -> QueryTypeSchemaReader.read(new QTypo()))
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

    assertThatThrownBy(() -> QueryTypeSchemaReader.read(untyped))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("has no JDBC type");
  }

  @Test
  void classicQClassWithVendorTypeFailsFast() {
    var vendorTypedTable =
        new RelationalPathBase<Tuple>(Tuple.class, "v", null, "vendor") {
          final NumberPath<Long> id =
              addMetadata(
                  createNumber("id", Long.class), ColumnMetadata.named("ID").ofType(Types.OTHER));
        };

    assertThatThrownBy(() -> QueryTypeSchemaReader.read(vendorTypedTable))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("without a portable DDL type");
  }

  @Test
  void resolvedSchemaIsSerializable() throws Exception {
    var bytes = new ByteArrayOutputStream();
    try (var out = new ObjectOutputStream(bytes)) {
      out.writeObject(QueryTypeSchemaReader.read(customer, order));
    }

    assertThat(bytes.size()).isPositive();
  }
}
