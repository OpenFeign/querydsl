package com.querydsl.sql;

import static com.querydsl.sql.SQLArrayExpressions.arrayAgg;
import static com.querydsl.sql.SQLArrayExpressions.unnest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.types.Expression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.sql.domain.QArrayRows;
import org.junit.jupiter.api.Test;

class SQLArrayExpressionTest {

  private static final QArrayRows a = QArrayRows.arrayRows;

  private static final NumberPath<Integer> tag = Expressions.numberPath(Integer.class, "tag");

  private static String serialize(SQLTemplates templates, Expression<?> expr) {
    var serializer = new SQLSerializer(new Configuration(templates));
    serializer.handle(expr);
    return serializer.toString();
  }

  private static String postgres(Expression<?> expr) {
    return serialize(new PostgreSQLTemplates(), expr);
  }

  @Test
  void postgresqlElementAccess() {
    assertThat(postgres(a.tags.element(1))).isEqualTo("(a.TAGS)[1]");
    assertThat(postgres(a.tags.element(a.id))).isEqualTo("(a.TAGS)[a.ID]");
    assertThat(postgres(arrayAgg(a.id).element(2))).isEqualTo("(array_agg(a.ID))[2]");
  }

  @Test
  void postgresqlSizes() {
    assertThat(postgres(a.tags.cardinality())).isEqualTo("cardinality(a.TAGS)");
    assertThat(postgres(a.tags.length(1))).isEqualTo("array_length(a.TAGS, 1)");
  }

  @Test
  void postgresqlAnyAll() {
    assertThat(postgres(a.id.eq(a.tags.any()))).isEqualTo("a.ID = any(a.TAGS)");
    assertThat(postgres(a.id.gt(a.tags.all()))).isEqualTo("a.ID > all(a.TAGS)");
    assertThat(postgres(a.id.eq(SQLArrayExpressions.any(new Integer[] {1, 2}))))
        .isEqualTo("a.ID = any(?)");
    assertThat(postgres(a.id.ne(SQLArrayExpressions.all(new Integer[] {1, 2}))))
        .isEqualTo("a.ID != all(?)");
  }

  @Test
  void postgresqlContainmentAndOverlap() {
    assertThat(postgres(a.tags.contains(new Integer[] {1}))).isEqualTo("a.TAGS @> ?");
    assertThat(postgres(a.tags.containedBy(new Integer[] {1, 2}))).isEqualTo("a.TAGS <@ ?");
    assertThat(postgres(a.tags.overlaps(a.tags).and(a.id.gt(1))))
        .isEqualTo("a.TAGS && a.TAGS and a.ID > ?");
  }

  @Test
  void postgresqlConstruction() {
    assertThat(postgres(a.tags.append(5))).isEqualTo("array_append(a.TAGS, ?)");
    assertThat(postgres(a.tags.concat(a.tags))).isEqualTo("array_cat(a.TAGS, a.TAGS)");
    assertThat(postgres(arrayAgg(a.id))).isEqualTo("array_agg(a.ID)");
    assertThat(postgres(arrayAgg(a.id, a.id.desc())))
        .isEqualTo("array_agg(a.ID order by a.ID desc)");
  }

  @Test
  void arrayAggTypes() {
    var agg = arrayAgg(a.id);

    assertThat(agg.getType()).isEqualTo(Integer[].class);
    assertThat(agg.getElementType()).isEqualTo(Integer.class);
    assertThat(a.tags.append(1).getType()).isEqualTo(Integer[].class);
  }

  @Test
  void unnestAsSource() {
    var query =
        new SQLQuery<Void>(new Configuration(new PostgreSQLTemplates()))
            .select(tag)
            .from(unnest(new Integer[] {1, 2}, tag));

    assertThat(query).hasToString("select tag\nfrom unnest(?) as tag(tag)");
  }

  @Test
  void h2() {
    var h2 = new H2Templates();

    assertThat(serialize(h2, a.tags.element(1))).isEqualTo("a.TAGS[1]");
    assertThat(serialize(h2, a.tags.cardinality())).isEqualTo("cardinality(a.TAGS)");
    assertThat(serialize(h2, a.id.eq(a.tags.any()))).isEqualTo("a.ID = any(a.TAGS)");
    assertThat(serialize(h2, a.tags.append(5))).isEqualTo("array_append(a.TAGS, ?)");
    assertThat(serialize(h2, a.tags.concat(a.tags))).isEqualTo("array_cat(a.TAGS, a.TAGS)");
    assertThat(serialize(h2, arrayAgg(a.id, a.id.asc())))
        .isEqualTo("array_agg(a.ID order by a.ID asc)");
  }

  @Test
  void hsqldb() {
    var hsqldb = new HSQLDBTemplates();

    assertThat(serialize(hsqldb, a.tags.element(1))).isEqualTo("a.TAGS[1]");
    assertThat(serialize(hsqldb, a.id.eq(a.tags.any())))
        .isEqualTo("a.ID = any(select * from unnest(a.TAGS))");
    assertThat(serialize(hsqldb, a.id.lt(a.tags.all())))
        .isEqualTo("a.ID < all(select * from unnest(a.TAGS))");
    assertThat(serialize(hsqldb, a.tags.concat(a.tags).element(1)))
        .isEqualTo("(a.TAGS || a.TAGS)[1]");
  }

  @Test
  void postgresqlOnlyOperatorsFailElsewhere() {
    assertThatThrownBy(() -> serialize(new H2Templates(), a.tags.contains(new Integer[] {1})))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("No pattern found for ARRAY_CONTAINS");
    assertThatThrownBy(() -> serialize(new HSQLDBTemplates(), a.tags.length(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("No pattern found for ARRAY_LENGTH");
    assertThatThrownBy(() -> serialize(new HSQLDBTemplates(), a.tags.append(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("No pattern found for ARRAY_APPEND");
    assertThatThrownBy(() -> serialize(new MySQLTemplates(), a.id.eq(a.tags.any())))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("No pattern found for ARRAY_ANY");
  }
}
