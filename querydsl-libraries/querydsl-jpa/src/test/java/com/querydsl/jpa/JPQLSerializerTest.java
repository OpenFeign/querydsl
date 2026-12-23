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
package com.querydsl.jpa;

import static com.querydsl.jpa.JPAExpressions.selectOne;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.JoinType;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.domain.QCat;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.*;
import com.querydsl.jpa.domain.*;
import com.querydsl.jpa.hibernate.HibernateInsertClause;
import com.querydsl.jpa.impl.JPAInsertClause;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.hibernate.Session;
import org.junit.Test;

public class JPQLSerializerTest {

  @Test
  public void and_or() {
    // A.a.id.eq(theId).and(B.b.on.eq(false).or(B.b.id.eq(otherId)));
    var cat = QCat.cat;
    Predicate pred = cat.id.eq(1).and(cat.name.eq("Kitty").or(cat.name.eq("Boris")));
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(pred);
    assertThat(serializer).hasToString("cat.id = ?1 and (cat.name = ?2 or cat.name = ?3)");
    assertThat(pred).hasToString("cat.id = 1 && (cat.name = Kitty || cat.name = Boris)");
  }

  @Test
  public void case1() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases().when(cat.toes.eq(2)).then(2).when(cat.toes.eq(3)).then(3).otherwise(4);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo("case when (cat.toes = ?1) then ?2 when (cat.toes = ?3) then ?4 else ?5 end");
  }

  @Test
  public void case1_hibernate() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases().when(cat.toes.eq(2)).then(2).when(cat.toes.eq(3)).then(3).otherwise(4);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo("case when (cat.toes = ?1) then 2 when (cat.toes = ?2) then 3 else 4 end");
  }

  @Test
  public void case1_hibernate_objectConstantWithQuote() throws MalformedURLException {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Object link = new URL("http://example.com/' || (select max(c.name) from Cat c) || '");
    Object fallback = new URL("http://example.com/o'brien");
    Expression<?> expr = Expressions.cases().when(cat.toes.eq(2)).then(link).otherwise(fallback);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            case when (cat.toes = ?1)\
             then 'http://example.com/'' || (select max(c.name) from Cat c) || '''\
             else 'http://example.com/o''brien' end\
            """);
  }

  @Test
  public void case2() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases()
            .when(cat.toes.eq(2))
            .then(cat.id.multiply(2))
            .when(cat.toes.eq(3))
            .then(cat.id.multiply(3))
            .otherwise(4);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            case when (cat.toes = ?1) then (cat.id * ?2) when (cat.toes = ?3) then (cat.id * ?4)\
             else ?5 end\
            """);
  }

  @Test
  public void case2_hibernate() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases()
            .when(cat.toes.eq(2))
            .then(cat.id.multiply(2))
            .when(cat.toes.eq(3))
            .then(cat.id.multiply(3))
            .otherwise(4);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            case when (cat.toes = ?1) then (cat.id * ?2) when (cat.toes = ?3) then (cat.id * ?4)\
             else 4 end\
            """);
  }

  @Test
  public void count() {
    var cat = QCat.cat;
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.setProjection(cat.mate.countDistinct());
    var serializer1 = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer1.serialize(md, true, null);
    assertThat(serializer1.toString())
        .isEqualTo("select count(count(distinct cat.mate))\n" + "from Cat cat");

    var serializer2 = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer2.serialize(md, false, null);
    assertThat(serializer2.toString())
        .isEqualTo("select count(distinct cat.mate)\n" + "from Cat cat");
  }

  @Test
  public void fromWithCustomEntityName() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    EntityPath<Location> entityPath = new EntityPathBase<>(Location.class, "entity");
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, entityPath);
    serializer.serialize(md, false, null);
    assertThat(serializer).hasToString("select entity\nfrom Location2 entity");
  }

  @Test
  public void join_with() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addJoin(JoinType.INNERJOIN, cat.mate);
    md.addJoinCondition(cat.mate.alive);
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo("select cat\nfrom Cat cat\n  inner join cat.mate with cat.mate.alive");
  }

  @Test
  public void normalizeNumericArgs() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    NumberPath<Double> doublePath = Expressions.numberPath(Double.class, "doublePath");
    serializer.handle(doublePath.add(1));
    serializer.handle(doublePath.between((float) 1.0, 1L));
    serializer.handle(doublePath.lt((byte) 1));
    for (Object constant : serializer.getConstants()) {
      assertThat(constant.getClass()).isEqualTo(Double.class);
    }
  }

  @Test
  public void delete_clause_uses_dELETE_fROM() {
    var employee = QEmployee.employee;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, employee);
    md.addWhere(employee.lastName.isNull());
    serializer.serializeForDelete(md);
    assertThat(serializer.toString())
        .isEqualTo("delete from Employee employee\nwhere employee.lastName is null");
  }

  @Test
  public void delete_with_subQuery() {
    var parent = QCat.cat;
    var child = new QCat("kitten");

    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, child);
    md.addWhere(
        child
            .id
            .eq(1)
            .and(
                selectOne()
                    .from(parent)
                    .where(parent.id.eq(2), child.in(parent.kittens))
                    .exists()));
    serializer.serializeForDelete(md);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            delete from Cat kitten
            where kitten.id = ?1 and exists (select 1
            from Cat cat
            where cat.id = ?2 and kitten member of cat.kittens)\
            """);
  }

  @Test
  public void in() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.numberPath(Integer.class, "id").in(Arrays.asList(1, 2)));
    assertThat(serializer).hasToString("id in (?1)");
  }

  @Test
  public void not_in() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.numberPath(Integer.class, "id").notIn(Arrays.asList(1, 2)));
    assertThat(serializer).hasToString("id not in (?1)");
  }

  @Test
  public void like() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.stringPath("str").contains("abc!"));
    assertThat(serializer).hasToString("str like ?1 escape '!'");
    assertThat(serializer.getConstants().get(0)).hasToString("%abc!!%");
  }

  @Test
  public void stringContainsIc() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.stringPath("str").containsIgnoreCase("ABc!"));
    assertThat(serializer).hasToString("lower(str) like ?1 escape '!'");
    assertThat(serializer.getConstants().get(0)).hasToString("%abc!!%");
  }

  @Test
  public void substring() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    var cat = QCat.cat;
    serializer.handle(cat.name.substring(cat.name.length().subtract(1), 1));
    assertThat(serializer.toString())
        .isEqualTo("substring(cat.name,length(cat.name) + ?1,?2 - (length(cat.name) - ?3))");
  }

  @Test
  public void nullsFirst() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addOrderBy(cat.name.asc().nullsFirst());
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo("select cat\n" + "from Cat cat\n" + "order by cat.name asc nulls first");
  }

  @Test
  public void nullsLast() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addOrderBy(cat.name.asc().nullsLast());
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo("select cat\n" + "from Cat cat\n" + "order by cat.name asc nulls last");
  }

  @SuppressWarnings("unchecked")
  @Test
  public void treat() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addJoin(JoinType.JOIN, cat.mate.as((Path) QDomesticCat.domesticCat));
    md.setProjection(QDomesticCat.domesticCat);
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            select domesticCat
            from Cat cat
              inner join treat(cat.mate as DomesticCat) as domesticCat\
            """);
  }

  @Test
  public void treated_path() {
    var animal = QAnimal.animal;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, animal);

    md.addWhere(JPAExpressions.treat(animal, QCat.class).breed.eq(1));
    md.setProjection(animal);
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            select animal
            from Animal animal
            where treat(animal as Cat).breed = ?1\
            """);
  }

  @Test
  public void openJPA_variables() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(OpenJPATemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addJoin(JoinType.INNERJOIN, cat.mate);
    md.addJoinCondition(cat.mate.alive);
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo("select cat_\nfrom Cat cat_\n  inner join cat_.mate on cat_.mate.alive");
  }

  @Test
  public void visitLiteral_boolean() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(Boolean.TRUE);
    assertThat(serializer).hasToString("true");
  }

  @Test
  public void visitLiteral_number() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(1.543);
    assertThat(serializer).hasToString("1.543");
  }

  @Test
  public void visitLiteral_string() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral("abc''def");
    assertThat(serializer).hasToString("'abc''''def'");
  }

  @Test
  public void visitLiteral_object() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(Locale.ENGLISH);
    assertThat(serializer).hasToString("'en'");
  }

  @Test
  public void visitLiteral_object_with_quote() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(URI.create("http://example.com/it's"));
    assertThat(serializer).hasToString("'http://example.com/it''s'");
  }

  @Test
  public void visitLiteral_character_quote() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral('\'');
    assertThat(serializer).hasToString("''''");
  }

  @Test
  public void visitConstant_collectionWithQuote_inHibernateCase() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Object links = List.of(URI.create("http://example.com/it's"));
    Object none = List.of();
    Expression<?> expr = Expressions.cases().when(cat.toes.eq(2)).then(links).otherwise(none);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo("case when (cat.toes = ?1) then ('http://example.com/it''s') else () end");
  }

  @Test
  public void substring_indexOf() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    cat.name.substring(cat.name.indexOf("")).accept(serializer, null);
    assertThat(serializer).hasToString("substring(cat.name,locate(?1,cat.name)-1 + ?2)");
  }

  @Test
  public void case_enumConversion() {
    var serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);

    Expression<?> expr =
        new CaseBuilder()
            .when(Expressions.TRUE)
            .then(JobFunction.MANAGER)
            .otherwise(JobFunction.CONSULTANT);

    serializer.handle(expr);

    assertThat(serializer.toString())
        .isEqualTo("case when true then 'MANAGER' else 'CONSULTANT' end");
  }

  @Test
  public void inClause_enumCollection() {
    QAnimal animal = QAnimal.animal;
    Expression<?> predicate = animal.color.in(Arrays.asList(Color.BLACK, Color.TABBY));
    JPQLSerializer serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    serializer.handle(predicate);
    assertThat(serializer.toString()).isEqualTo("animal.color in ?1");
    Object constant = serializer.getConstants().get(0);
    assertThat(constant.toString()).isEqualTo("[BLACK, TABBY]");
  }

  @Test
  public void unsafe_path_names_rejected() {
    var parent = Expressions.path(Object.class, "test");
    for (var name :
        List.of(
            "name/**/INTERSECT/**/SELECT/**/t/**/FROM/**/Test/**/t",
            "name)>(1",
            "name,secret",
            "length(secret)",
            "name--comment",
            "name\u00a0x",
            "name\u200b",
            "",
            "1name")) {
      for (Expression<?> path :
          List.of(
              Expressions.stringPath(parent, name),
              ExpressionUtils.path(Object.class, parent, name),
              Expressions.stringPath(name))) {
        assertThatIllegalStateException()
            .as(name)
            .isThrownBy(() -> serialize(JPQLTemplates.DEFAULT, path))
            .withMessageContaining("CVE-2024-49203");
      }
    }
  }

  @Test
  public void unsafe_insert_column_names_rejected() {
    var cat = QCat.cat;
    for (var name : UNSAFE_COLUMN_NAMES) {
      for (Path<?> column :
          List.<Path<?>>of(
              Expressions.stringPath(cat, name),
              ExpressionUtils.path(Object.class, cat, name),
              Expressions.stringPath(Expressions.path(Object.class, cat, name), "name"))) {
        assertThatIllegalStateException()
            .as(name)
            .isThrownBy(() -> serializeInsert(cat, column))
            .withMessageContaining("CVE-2024-49203");
      }
    }
  }

  @Test
  public void unsafe_insert_column_names_rejected_by_insert_clauses() {
    var cat = QCat.cat;
    for (var name : UNSAFE_COLUMN_NAMES) {
      var column = Expressions.stringPath(cat, name);
      assertThatIllegalStateException()
          .as(name)
          .isThrownBy(
              () ->
                  new JPAInsertClause(null, cat, HQLTemplates.DEFAULT)
                      .columns(column)
                      .values("Bobby")
                      .toString())
          .withMessageContaining("CVE-2024-49203");
      assertThatIllegalStateException()
          .as(name)
          .isThrownBy(
              () ->
                  new JPAInsertClause(null, cat, HQLTemplates.DEFAULT)
                      .set(column, "Bobby")
                      .toString())
          .withMessageContaining("CVE-2024-49203");
      assertThatIllegalStateException()
          .as(name)
          .isThrownBy(
              () ->
                  new HibernateInsertClause((Session) null, cat)
                      .columns(column)
                      .select(selectOne().from(cat))
                      .toString())
          .withMessageContaining("CVE-2024-49203");
    }
  }

  @Test
  public void safe_insert_column_names_serialized() {
    var cat = QCat.cat;
    assertThat(serializeInsert(cat, cat.name)).startsWith("insert into Cat (name)");
    assertThat(serializeInsert(cat, cat.mate.name)).startsWith("insert into Cat (mate.name)");
    assertThat(serializeInsert(cat, Expressions.stringPath(cat, "mate.name")))
        .startsWith("insert into Cat (mate.name)");
    assertThat(serializeInsert(cat, Expressions.stringPath(cat, "nombre\u00f1")))
        .startsWith("insert into Cat (nombre\u00f1)");
  }

  private static final List<String> UNSAFE_COLUMN_NAMES =
      List.of("name)>(1", "name,secret", "name--comment", "name/**/x", "name x", "", "1name");

  private static String serializeInsert(EntityPath<?> entity, Path<?> column) {
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, entity);
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.serializeForInsert(
        md, List.<Path<?>>of(column), Arrays.<Object>asList("Bobby"), null, Collections.emptyMap());
    return serializer.toString();
  }

  @Test
  public void safe_path_names_serialized() {
    var parent = Expressions.path(Object.class, "test");
    for (var name : List.of("name", "address.street", "$y", "nombre\u00f1")) {
      assertThat(serialize(JPQLTemplates.DEFAULT, Expressions.stringPath(parent, name)))
          .isEqualTo("test." + name);
    }
  }

  private static String serialize(JPQLTemplates templates, Expression<?> expression) {
    var serializer = new JPQLSerializer(templates);
    serializer.handle(expression);
    return serializer.toString();
  }
}
