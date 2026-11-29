package com.querydsl.sql.duckdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.QueryException;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.dsl.ComparablePath;
import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.ColumnMetadata;
import com.querydsl.sql.Connections;
import com.querydsl.sql.DatePart;
import com.querydsl.sql.DuckDBTemplates;
import com.querydsl.sql.RelationalPathBase;
import com.querydsl.sql.SQLExpressions;
import com.querydsl.sql.SQLTemplatesRegistry;
import com.querydsl.sql.domain.QEmployee;
import java.math.BigInteger;
import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.DuckDB")
public class DuckDBQueryFactoryTest {

  private static final QEmployee employee = new QEmployee("e");

  private static final QAccount account = new QAccount();

  private static class QAccount extends RelationalPathBase<QAccount> {

    final NumberPath<BigInteger> id = createNumber("id", BigInteger.class);

    final NumberPath<BigInteger> balance = createNumber("balance", BigInteger.class);

    final NumberPath<BigInteger> total = createNumber("total", BigInteger.class);

    final ComparablePath<UUID> externalId = createComparable("externalId", UUID.class);

    QAccount() {
      super(QAccount.class, "account", "", "ACCOUNT");
      addMetadata(id, ColumnMetadata.named("ID"));
      addMetadata(balance, ColumnMetadata.named("BALANCE"));
      addMetadata(total, ColumnMetadata.named("TOTAL"));
      addMetadata(externalId, ColumnMetadata.named("EXTERNAL_ID"));
    }
  }

  private DuckDBQueryFactory queryFactory;

  @BeforeAll
  public static void setUpClass() throws Exception {
    Connections.initDuckDB();
    Connections.getStatement()
        .execute(
            "create table ACCOUNT (ID hugeint primary key, BALANCE ubigint, TOTAL uhugeint, EXTERNAL_ID uuid)");
  }

  @AfterAll
  public static void tearDownClass() throws Exception {
    Connections.close();
  }

  @BeforeEach
  public void setUp() {
    var connection = Connections.getConnection();
    queryFactory = new DuckDBQueryFactory(DuckDBTemplates.DEFAULT, () -> connection);
  }

  @AfterEach
  public void tearDown() {
    queryFactory.delete(employee).where(employee.id.goe(500)).execute();
  }

  @Test
  public void registry_detectsDuckDB() throws Exception {
    var metaData = Connections.getConnection().getMetaData();
    assertThat(new SQLTemplatesRegistry().getTemplates(metaData))
        .isInstanceOf(DuckDBTemplates.class);
  }

  @Test
  public void qualify() {
    var query =
        queryFactory
            .select(employee.firstname)
            .from(employee)
            .where(employee.superiorId.isNotNull())
            .qualify(
                SQLExpressions.rowNumber()
                    .over()
                    .partitionBy(employee.superiorId)
                    .orderBy(employee.salary.desc())
                    .eq(1L))
            .orderBy(employee.firstname.asc());

    assertThat(query.toString())
        .isEqualTo(
            """
            select e.FIRSTNAME
            from EMPLOYEE e
            where e.SUPERIOR_ID is not null
            qualify row_number() over (partition by e.SUPERIOR_ID order by e.SALARY desc) = ?
            order by e.FIRSTNAME asc""");
    assertThat(query.fetch()).containsExactly("Jennifer", "Joe");
  }

  @Test
  public void forUpdate_isRejected() {
    var query = queryFactory.selectFrom(employee);
    assertThatThrownBy(query::forUpdate)
        .isInstanceOf(QueryException.class)
        .hasMessage("DuckDB does not support FOR UPDATE");
  }

  @Test
  public void forShare_isRejected() {
    assertThatThrownBy(() -> queryFactory.selectFrom(employee).forShare())
        .isInstanceOf(QueryException.class)
        .hasMessage("DuckDB does not support FOR SHARE");
    assertThatThrownBy(() -> queryFactory.selectFrom(employee).forShare(true))
        .isInstanceOf(QueryException.class)
        .hasMessage("DuckDB does not support FOR SHARE");
  }

  @Test
  public void datediff_timeUnits_overMoreThanAMonth() {
    var start = Timestamp.valueOf("2020-01-01 23:00:00");
    var end = Timestamp.valueOf("2020-03-02 01:00:30");

    assertThat(datediff(DatePart.hour, start, end)).isEqualTo(1442);
    assertThat(datediff(DatePart.minute, start, end)).isEqualTo(86520);
    assertThat(datediff(DatePart.second, start, end)).isEqualTo(5191230);
    assertThat(datediff(DatePart.hour, end, start)).isEqualTo(-1442);
    assertThat(datediff(DatePart.minute, end, start)).isEqualTo(-86520);
    assertThat(datediff(DatePart.second, end, start)).isEqualTo(-5191230);
  }

  @Test
  public void datediff_timeUnits_acrossLeapDay() {
    var start = Timestamp.valueOf("2020-01-31 10:30:15");
    var end = Timestamp.valueOf("2020-03-01 09:15:10");

    assertThat(datediff(DatePart.hour, start, end)).isEqualTo(718);
    assertThat(datediff(DatePart.minute, start, end)).isEqualTo(43124);
    assertThat(datediff(DatePart.second, start, end)).isEqualTo(2587495);
  }

  @Test
  public void hugeint_ubigint_uuid_roundTrip() {
    var id = new BigInteger("170141183460469231731687303715884105727");
    var balance = new BigInteger("18446744073709551615");
    var total = new BigInteger("340282366920938463463374607431768211455");
    var externalId = UUID.randomUUID();

    queryFactory
        .insert(account)
        .set(account.id, id)
        .set(account.balance, balance)
        .set(account.total, total)
        .set(account.externalId, externalId)
        .execute();

    var row =
        queryFactory
            .select(account.id, account.balance, account.total, account.externalId)
            .from(account)
            .fetchOne();
    assertThat(row.get(account.id)).isEqualTo(id);
    assertThat(row.get(account.balance)).isEqualTo(balance);
    assertThat(row.get(account.total)).isEqualTo(total);
    assertThat(row.get(account.externalId)).isEqualTo(externalId);
  }

  @Test
  public void insertOrIgnore() {
    var insert = queryFactory.insertOrIgnore(employee).set(employee.id, 500);
    assertThat(insert.toString()).isEqualTo("insert or ignore into EMPLOYEE (ID)\nvalues (?)");
    assertThat(insert.set(employee.firstname, "First").execute()).isOne();

    assertThat(
            queryFactory
                .insertOrIgnore(employee)
                .set(employee.id, 500)
                .set(employee.firstname, "Second")
                .execute())
        .isZero();
    assertThat(firstname(500)).isEqualTo("First");
  }

  @Test
  public void insertOrReplace() {
    insertEmployee(501, "First");

    queryFactory
        .insertOrReplace(employee)
        .set(employee.id, 501)
        .set(employee.firstname, "Second")
        .execute();

    assertThat(firstname(501)).isEqualTo("Second");
  }

  @Test
  public void insertOnConflictDoNothing() {
    insertEmployee(502, "First");

    var insert =
        queryFactory
            .insertOnConflictDoNothing(employee, employee.id)
            .set(employee.id, 502)
            .set(employee.firstname, "Second");

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into EMPLOYEE (ID, FIRSTNAME)
            values (?, ?)
            on conflict (ID) do nothing""");
    assertThat(insert.execute()).isZero();
    assertThat(firstname(502)).isEqualTo("First");
  }

  @Test
  public void insertOnConflictDoUpdate() {
    insertEmployee(503, "First");

    var insert =
        queryFactory
            .insertOnConflictDoUpdate(
                employee, new Path<?>[] {employee.id}, employee.firstname, employee.lastname)
            .set(employee.id, 503)
            .set(employee.firstname, "Second")
            .set(employee.lastname, "Last");

    assertThat(insert.toString())
        .isEqualTo(
            """
            insert into EMPLOYEE (ID, FIRSTNAME, LASTNAME)
            values (?, ?, ?)
            on conflict (ID) do update set FIRSTNAME = excluded.FIRSTNAME, \
            LASTNAME = excluded.LASTNAME""");
    assertThat(insert.execute()).isOne();
    assertThat(firstname(503)).isEqualTo("Second");
  }

  @Test
  public void insertOnConflictDoUpdate_withoutConflictTarget() {
    insertEmployee(504, "First");

    queryFactory
        .insertOnConflictDoUpdate(employee, new Path<?>[0], employee.firstname)
        .set(employee.id, 504)
        .set(employee.firstname, "Second")
        .execute();

    assertThat(firstname(504)).isEqualTo("Second");
  }

  @Test
  public void batchInsert_update_delete() {
    var insert = queryFactory.insert(employee);
    for (var id = 510; id < 515; id++) {
      insert.set(employee.id, id).set(employee.firstname, "Batch").addBatch();
    }
    assertThat(insert.execute()).isEqualTo(5);

    assertThat(
            queryFactory
                .update(employee)
                .set(employee.lastname, "Updated")
                .where(employee.firstname.eq("Batch"))
                .execute())
        .isEqualTo(5);
    assertThat(
            queryFactory
                .delete(employee)
                .where(employee.lastname.eq("Updated"), employee.id.lt(512))
                .execute())
        .isEqualTo(2);
    assertThat(queryFactory.selectFrom(employee).where(employee.firstname.eq("Batch")).fetchCount())
        .isEqualTo(3);
  }

  @Test
  public void insert_withGeneratedKey() {
    Integer id =
        queryFactory
            .insert(employee)
            .set(employee.firstname, "Generated")
            .executeWithKey(employee.id);

    assertThat(id).isGreaterThanOrEqualTo(100);
    assertThat(firstname(id)).isEqualTo("Generated");
    queryFactory.delete(employee).where(employee.id.eq(id)).execute();
  }

  private Integer datediff(DatePart unit, Timestamp start, Timestamp end) {
    DateTimeExpression<Timestamp> endExpr =
        Expressions.dateTimeTemplate(Timestamp.class, "{0}", end);
    return queryFactory.select(SQLExpressions.datediff(unit, start, endExpr)).fetchOne();
  }

  private void insertEmployee(int id, String firstname) {
    queryFactory.insert(employee).set(employee.id, id).set(employee.firstname, firstname).execute();
  }

  private String firstname(int id) {
    return queryFactory
        .select(employee.firstname)
        .from(employee)
        .where(employee.id.eq(id))
        .fetchOne();
  }
}
