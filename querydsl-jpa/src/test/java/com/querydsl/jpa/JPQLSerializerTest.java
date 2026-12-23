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
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.querydsl.core.DefaultQueryMetadata;
import com.querydsl.core.JoinType;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.domain.QAnimal;
import com.querydsl.core.domain.QCat;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.dsl.EntityPathBase;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.jpa.domain.JobFunction;
import com.querydsl.jpa.domain.Location;
import com.querydsl.jpa.domain.QDomesticCat;
import com.querydsl.jpa.domain.QEmployee;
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
    QCat cat = QCat.cat;
    Predicate pred = cat.id.eq(1).and(cat.name.eq("Kitty").or(cat.name.eq("Boris")));
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(pred);
    assertEquals("cat.id = ?1 and (cat.name = ?2 or cat.name = ?3)", serializer.toString());
    assertEquals("cat.id = 1 && (cat.name = Kitty || cat.name = Boris)", pred.toString());
  }

  @Test
  public void case1() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases().when(cat.toes.eq(2)).then(2).when(cat.toes.eq(3)).then(3).otherwise(4);
    serializer.handle(expr);
    assertEquals(
        "case when (cat.toes = ?1) then ?2 when (cat.toes = ?3) then ?4 else ?5 end",
        serializer.toString());
  }

  @Test
  public void case1_hibernate() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases().when(cat.toes.eq(2)).then(2).when(cat.toes.eq(3)).then(3).otherwise(4);
    serializer.handle(expr);
    assertEquals(
        "case when (cat.toes = ?1) then ?2 when (cat.toes = ?3) then ?4 else 4 end",
        serializer.toString());
  }

  @Test
  public void case1_hibernate_objectConstantWithQuote() throws MalformedURLException {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Object fallback = "none";
    Object link = new URL("http://example.com/' end || cat.name || case when 1 = 1 then '' else '");
    Expression<?> expr = Expressions.cases().when(cat.toes.eq(2)).then(fallback).otherwise(link);
    serializer.handle(expr);
    assertEquals(
        "case when (cat.toes = ?1) then ?2 else"
            + " 'http://example.com/'' end || cat.name || case when 1 = 1 then '''' else ''' end",
        serializer.toString());
  }

  @Test
  public void caseForEq_hibernate_objectConstantWithQuote() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Object fallback = "none";
    Object link = URI.create("http://example.com/it's");
    Expression<?> expr = cat.toes.when(2).then(fallback).otherwise(link);
    serializer.handle(expr);
    assertEquals(
        "case when cat.toes = ?1 then ?2 else 'http://example.com/it''s' end",
        serializer.toString());
  }

  @Test
  public void case2() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases()
            .when(cat.toes.eq(2))
            .then(cat.id.multiply(2))
            .when(cat.toes.eq(3))
            .then(cat.id.multiply(3))
            .otherwise(4);
    serializer.handle(expr);
    assertEquals(
        "case when (cat.toes = ?1) then (cat.id * ?2) when (cat.toes = ?3) then (cat.id * ?4) else ?5 end",
        serializer.toString());
  }

  @Test
  public void case2_hibernate() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Expression<?> expr =
        Expressions.cases()
            .when(cat.toes.eq(2))
            .then(cat.id.multiply(2))
            .when(cat.toes.eq(3))
            .then(cat.id.multiply(3))
            .otherwise(4);
    serializer.handle(expr);
    assertEquals(
        "case when (cat.toes = ?1) then (cat.id * ?2) when (cat.toes = ?3) then (cat.id * ?4) else 4 end",
        serializer.toString());
  }

  @Test
  public void count() {
    QCat cat = QCat.cat;
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.setProjection(cat.mate.countDistinct());
    JPQLSerializer serializer1 = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer1.serialize(md, true, null);
    assertEquals(
        "select count(count(distinct cat.mate))\n" + "from Cat cat", serializer1.toString());

    JPQLSerializer serializer2 = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer2.serialize(md, false, null);
    assertEquals("select count(distinct cat.mate)\n" + "from Cat cat", serializer2.toString());
  }

  @Test
  public void fromWithCustomEntityName() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    EntityPath<Location> entityPath = new EntityPathBase<Location>(Location.class, "entity");
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, entityPath);
    serializer.serialize(md, false, null);
    assertEquals("select entity\nfrom Location2 entity", serializer.toString());
  }

  @Test
  public void join_with() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addJoin(JoinType.INNERJOIN, cat.mate);
    md.addJoinCondition(cat.mate.alive);
    serializer.serialize(md, false, null);
    assertEquals(
        "select cat\nfrom Cat cat\n  inner join cat.mate with cat.mate.alive",
        serializer.toString());
  }

  @Test
  public void normalizeNumericArgs() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    NumberPath<Double> doublePath = Expressions.numberPath(Double.class, "doublePath");
    serializer.handle(doublePath.add(1));
    serializer.handle(doublePath.between((float) 1.0, 1L));
    serializer.handle(doublePath.lt((byte) 1));
    for (Object constant : serializer.getConstants()) {
      assertEquals(Double.class, constant.getClass());
    }
  }

  @Test
  public void delete_clause_uses_dELETE_fROM() {
    QEmployee employee = QEmployee.employee;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, employee);
    md.addWhere(employee.lastName.isNull());
    serializer.serializeForDelete(md);
    assertEquals(
        "delete from Employee employee\nwhere employee.lastName is null", serializer.toString());
  }

  @Test
  public void delete_with_subQuery() {
    QCat parent = QCat.cat;
    QCat child = new QCat("kitten");

    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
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
    assertEquals(
        "delete from Cat kitten\n"
            + "where kitten.id = ?1 and exists (select 1\n"
            + "from Cat cat\nwhere cat.id = ?2 and kitten member of cat.kittens)",
        serializer.toString());
  }

  @Test
  public void in() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.numberPath(Integer.class, "id").in(Arrays.asList(1, 2)));
    assertEquals("id in (?1)", serializer.toString());
  }

  @Test
  public void not_in() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.numberPath(Integer.class, "id").notIn(Arrays.asList(1, 2)));
    assertEquals("id not in (?1)", serializer.toString());
  }

  @Test
  public void like() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.stringPath("str").contains("abc!"));
    assertEquals("str like ?1 escape '!'", serializer.toString());
    assertEquals("%abc!!%", serializer.getConstants().get(0).toString());
  }

  @Test
  public void stringContainsIc() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.handle(Expressions.stringPath("str").containsIgnoreCase("ABc!"));
    assertEquals("lower(str) like ?1 escape '!'", serializer.toString());
    assertEquals("%abc!!%", serializer.getConstants().get(0).toString());
  }

  @Test
  public void substring() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QCat cat = QCat.cat;
    serializer.handle(cat.name.substring(cat.name.length().subtract(1), 1));
    assertEquals(
        "substring(cat.name,length(cat.name) + ?1,?2 - (length(cat.name) - ?3))",
        serializer.toString());
  }

  @Test
  public void nullsFirst() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addOrderBy(cat.name.asc().nullsFirst());
    serializer.serialize(md, false, null);
    assertEquals(
        "select cat\n" + "from Cat cat\n" + "order by cat.name asc nulls first",
        serializer.toString());
  }

  @Test
  public void nullsLast() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addOrderBy(cat.name.asc().nullsLast());
    serializer.serialize(md, false, null);
    assertEquals(
        "select cat\n" + "from Cat cat\n" + "order by cat.name asc nulls last",
        serializer.toString());
  }

  @SuppressWarnings("unchecked")
  @Test
  public void treat() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addJoin(JoinType.JOIN, cat.mate.as((Path) QDomesticCat.domesticCat));
    md.setProjection(QDomesticCat.domesticCat);
    serializer.serialize(md, false, null);
    assertEquals(
        "select domesticCat\n"
            + "from Cat cat\n"
            + "  inner join treat(cat.mate as DomesticCat) as domesticCat",
        serializer.toString());
  }

  @Test
  public void treated_path() {
    QAnimal animal = QAnimal.animal;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, animal);

    md.addWhere(JPAExpressions.treat(animal, QCat.class).breed.eq(1));
    md.setProjection(animal);
    serializer.serialize(md, false, null);
    assertEquals(
        "select animal\n" + "from Animal animal\n" + "where treat(animal as Cat).breed = ?1",
        serializer.toString());
  }

  @Test
  public void openJPA_variables() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(OpenJPATemplates.DEFAULT);
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);
    md.addJoin(JoinType.INNERJOIN, cat.mate);
    md.addJoinCondition(cat.mate.alive);
    serializer.serialize(md, false, null);
    assertEquals(
        "select cat_\nfrom Cat cat_\n  inner join cat_.mate on cat_.mate.alive",
        serializer.toString());
  }

  @Test
  public void visitLiteral_boolean() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(Boolean.TRUE);
    assertEquals("true", serializer.toString());
  }

  @Test
  public void visitLiteral_number() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(1.543);
    assertEquals("1.543", serializer.toString());
  }

  @Test
  public void visitLiteral_string() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral("abc''def");
    assertEquals("'abc''''def'", serializer.toString());
  }

  @Test
  public void visitLiteral_enum() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(JobFunction.MANAGER);
    assertEquals("com.querydsl.jpa.domain.JobFunction.MANAGER", serializer.toString());
  }

  @Test
  public void visitLiteral_object() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(Locale.ENGLISH);
    assertEquals("'en'", serializer.toString());
  }

  @Test
  public void visitLiteral_object_with_quote() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(URI.create("http://example.com/it's"));
    assertEquals("'http://example.com/it''s'", serializer.toString());
  }

  @Test
  public void visitLiteral_character_quote() {
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral('\'');
    assertEquals("''''", serializer.toString());
  }

  @Test
  public void visitConstant_collectionWithQuote_inHibernateCase() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Object none = "none";
    Object links = Arrays.asList(URI.create("http://example.com/it's"));
    Expression<?> expr = Expressions.cases().when(cat.toes.eq(2)).then(none).otherwise(links);
    serializer.handle(expr);
    assertEquals(
        "case when (cat.toes = ?1) then ?2 else ('http://example.com/it''s') end",
        serializer.toString());
  }

  @Test
  public void substring_indexOf() {
    QCat cat = QCat.cat;
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    cat.name.substring(cat.name.indexOf("")).accept(serializer, null);
    assertEquals("substring(cat.name,locate(?1,cat.name)-1 + ?2)", serializer.toString());
  }

  @Test
  public void unsafe_path_names_rejected() {
    Path<Object> parent = Expressions.path(Object.class, "test");
    for (String name :
        Arrays.asList(
            "name/**/INTERSECT/**/SELECT/**/t/**/FROM/**/Test/**/t",
            "name)>(1",
            "name,secret",
            "length(secret)",
            "name--comment",
            "name\u00a0x",
            "name\u200b",
            "",
            "1name")) {
      List<Expression<?>> paths =
          Arrays.<Expression<?>>asList(
              Expressions.stringPath(parent, name),
              ExpressionUtils.path(Object.class, parent, name),
              Expressions.stringPath(name));
      for (Expression<?> path : paths) {
        IllegalStateException error =
            assertThrows(IllegalStateException.class, () -> serialize(path));
        assertTrue(name, error.getMessage().contains("CVE-2024-49203"));
      }
    }
  }

  @Test
  public void unsafe_insert_column_names_rejected() {
    QCat cat = QCat.cat;
    for (String name : UNSAFE_COLUMN_NAMES) {
      List<Path<?>> columns =
          Arrays.<Path<?>>asList(
              Expressions.stringPath(cat, name),
              ExpressionUtils.path(Object.class, cat, name),
              Expressions.stringPath(Expressions.path(Object.class, cat, name), "name"));
      for (Path<?> column : columns) {
        IllegalStateException error =
            assertThrows(name, IllegalStateException.class, () -> serializeInsert(cat, column));
        assertTrue(name, error.getMessage().contains("CVE-2024-49203"));
      }
    }
  }

  @Test
  public void unsafe_insert_column_names_rejected_by_insert_clauses() {
    QCat cat = QCat.cat;
    for (String name : UNSAFE_COLUMN_NAMES) {
      Path<String> column = Expressions.stringPath(cat, name);
      IllegalStateException error =
          assertThrows(
              name,
              IllegalStateException.class,
              () ->
                  new JPAInsertClause(null, cat, HQLTemplates.DEFAULT)
                      .columns(column)
                      .values("Bobby")
                      .toString());
      assertTrue(name, error.getMessage().contains("CVE-2024-49203"));
      error =
          assertThrows(
              name,
              IllegalStateException.class,
              () ->
                  new JPAInsertClause(null, cat, HQLTemplates.DEFAULT)
                      .set(column, "Bobby")
                      .toString());
      assertTrue(name, error.getMessage().contains("CVE-2024-49203"));
      error =
          assertThrows(
              name,
              IllegalStateException.class,
              () ->
                  new HibernateInsertClause((Session) null, cat)
                      .columns(column)
                      .select(selectOne().from(cat))
                      .toString());
      assertTrue(name, error.getMessage().contains("CVE-2024-49203"));
    }
  }

  @Test
  public void safe_insert_column_names_serialized() {
    QCat cat = QCat.cat;
    assertTrue(serializeInsert(cat, cat.name).startsWith("insert into Cat (name)"));
    assertTrue(serializeInsert(cat, cat.mate.name).startsWith("insert into Cat (mate.name)"));
    assertTrue(
        serializeInsert(cat, Expressions.stringPath(cat, "mate.name"))
            .startsWith("insert into Cat (mate.name)"));
    assertTrue(
        serializeInsert(cat, Expressions.stringPath(cat, "nombre\u00f1"))
            .startsWith("insert into Cat (nombre\u00f1)"));
  }

  private static final List<String> UNSAFE_COLUMN_NAMES =
      Arrays.asList("name)>(1", "name,secret", "name--comment", "name/**/x", "name x", "", "1name");

  private static String serializeInsert(EntityPath<?> entity, Path<?> column) {
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, entity);
    JPQLSerializer serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.serializeForInsert(
        md,
        Collections.<Path<?>>singletonList(column),
        Collections.<Object>singletonList("Bobby"),
        null,
        Collections.emptyMap());
    return serializer.toString();
  }

  @Test
  public void safe_path_names_serialized() {
    Path<Object> parent = Expressions.path(Object.class, "test");
    for (String name : Arrays.asList("name", "address.street", "$y", "nombre\u00f1")) {
      assertEquals("test." + name, serialize(Expressions.stringPath(parent, name)));
    }
  }

  private static String serialize(Expression<?> expression) {
    JPQLSerializer serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    serializer.handle(expression);
    return serializer.toString();
  }
}
