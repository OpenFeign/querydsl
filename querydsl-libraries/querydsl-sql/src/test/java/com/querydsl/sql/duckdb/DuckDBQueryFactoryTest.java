package com.querydsl.sql.duckdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.QueryException;
import com.querydsl.core.types.Path;
import com.querydsl.sql.Connections;
import com.querydsl.sql.DuckDBTemplates;
import com.querydsl.sql.SQLExpressions;
import com.querydsl.sql.SQLTemplatesRegistry;
import com.querydsl.sql.domain.QEmployee;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("com.querydsl.core.testutil.DuckDB")
public class DuckDBQueryFactoryTest {

  private static final QEmployee employee = new QEmployee("e");

  private DuckDBQueryFactory queryFactory;

  @BeforeAll
  public static void setUpClass() throws Exception {
    Connections.initDuckDB();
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
        .isInstanceOf(QueryException.class);
    assertThatThrownBy(() -> queryFactory.selectFrom(employee).forShare(true))
        .isInstanceOf(QueryException.class);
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
