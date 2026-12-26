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
import com.querydsl.core.QueryFlag;
import com.querydsl.core.QueryMetadata;
import com.querydsl.core.domain.QCat;
import com.querydsl.core.types.ConstantImpl;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.SubQueryExpression;
import com.querydsl.core.types.dsl.*;
import com.querydsl.jpa.domain.*;
import com.querydsl.jpa.hibernate.HQLOps;
import com.querydsl.jpa.hibernate.HibernateInsertClause;
import com.querydsl.jpa.impl.JPAInsertClause;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.hibernate.Session;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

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
  public void case1_hibernate_objectConstantWithQuote() {
    var cat = QCat.cat;
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    Object tag = Locale.of("en", "", "' || (select max(c.name) from Cat c) || '");
    Object fallback = Locale.of("en", "", "o'brien");
    Expression<?> expr = Expressions.cases().when(cat.toes.eq(2)).then(tag).otherwise(fallback);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo(
            """
            case when (cat.toes = ?1)\
             then 'en__'' || (select max(c.name) from Cat c) || '''\
             else 'en__o''brien' end\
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
    var md = countMetadata(cat, cat.mate.countDistinct());
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select count(distinct cat.mate) as counted_column1
            from Cat cat) counted_rows\
            """);

    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.serialize(md, false, null);
    assertThat(serializer.toString())
        .isEqualTo("select count(distinct cat.mate)\n" + "from Cat cat");
  }

  @Test
  public void count_groupBy_nullable_property() {
    var cat = QCat.cat;
    var md = countMetadata(cat, null);
    md.addGroupBy(cat.name);
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(distinct cat.name) + case when count(cat.name) < count(cat) then 1 else 0 end
            from Cat cat\
            """);
  }

  @Test
  public void count_distinct_tuple_from_subquery() {
    var cat = QCat.cat;
    var md = countMetadata(cat, Projections.tuple(cat.name.as("catName"), cat.breed));
    md.setDistinct(true);
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select distinct cat.name as catName, cat.breed as counted_column2
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_groupBy_having_from_subquery() {
    var cat = QCat.cat;
    var md = countMetadata(cat, Projections.tuple(cat.name.as("catName"), cat.breed));
    md.addGroupBy(cat.name);
    md.addGroupBy(cat.breed);
    md.addHaving(cat.count().gt(1));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select cat.name as counted_column1, cat.breed as counted_column2
            from Cat cat
            group by cat.name, cat.breed
            having count(cat) > ?1) counted_rows\
            """);
  }

  @Test
  public void count_nullable_property() {
    var cat = QCat.cat;
    assertThat(countQuery(HQLTemplates.DEFAULT, countMetadata(cat, cat.name)))
        .isEqualTo("select count(cat)\nfrom Cat cat");
  }

  @Test
  public void count_nested_property() {
    var cat = QCat.cat;
    assertThat(countQuery(EclipseLinkTemplates.DEFAULT, countMetadata(cat, cat.mate.name)))
        .isEqualTo("select count(cat.mate.name)\nfrom Cat cat");
  }

  @Test
  public void count_nested_property_from_subquery_hibernate() {
    var cat = QCat.cat;
    assertThat(countQuery(HQLTemplates.DEFAULT, countMetadata(cat, cat.mate.id)))
        .isEqualTo(
            """
            select count(*)
            from (select cat.mate.id as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_nullable_path_builder_property() {
    var cat = new PathBuilder<>(Cat.class, "cat");
    assertThat(countQuery(HQLTemplates.DEFAULT, countMetadata(cat, cat.get("name"))))
        .isEqualTo("select count(cat)\nfrom Cat cat");
  }

  @Test
  public void count_nested_path_builder_property_from_subquery_hibernate() {
    var cat = new PathBuilder<>(Cat.class, "cat");
    assertThat(countQuery(HQLTemplates.DEFAULT, countMetadata(cat, cat.get("mate").get("name"))))
        .isEqualTo(
            """
            select count(*)
            from (select cat.mate.name as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_left_joined_alias() {
    var cat = QCat.cat;
    var mate = new QCat("mate");
    var md = countMetadata(cat, mate);
    md.addJoin(JoinType.LEFTJOIN, cat.mate.as(mate));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(cat)
            from Cat cat
              left join cat.mate as mate\
            """);
  }

  @Test
  public void count_distinct_left_joined_alias_plus_null_row() {
    var cat = QCat.cat;
    var mate = new QCat("mate");
    var md = countMetadata(cat, mate);
    md.addJoin(JoinType.LEFTJOIN, cat.mate.as(mate));
    md.setDistinct(true);
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(distinct mate) + case when count(mate) < count(cat) then 1 else 0 end
            from Cat cat
              left join cat.mate as mate\
            """);
  }

  @Test
  public void count_entity_valued_simple_path() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    var md = countMetadata(cat, Expressions.path(Cat.class, cat, "mate"));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select cat.mate as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_distinct_entity_valued_simple_path() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    var md = countMetadata(cat, Expressions.path(Cat.class, cat, "mate"));
    md.setDistinct(true);
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select distinct cat.mate as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_untyped_simple_path() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    var md = countMetadata(cat, Expressions.path(Object.class, cat, "mate"));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select cat.mate as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_interface_typed_simple_path() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    var md = countMetadata(cat, Expressions.path(Serializable.class, cat, "mate"));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select cat.mate as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  @Test
  public void count_property_of_right_joined_alias() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    var mate = new com.querydsl.jpa.domain.QCat("mate");
    var md = countMetadata(cat, mate.name);
    md.addJoin(JoinType.RIGHTJOIN, cat.mate.as(mate));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select mate.name as counted_column1
            from Cat cat
              right join cat.mate as mate) counted_rows\
            """);
  }

  @Test
  public void count_property_of_with_clause_alias() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    var felix = new com.querydsl.jpa.domain.QCat("felix");
    var md = countMetadata(felix, felix.bodyWeight);
    md.addFlag(
        new QueryFlag(
            QueryFlag.Position.WITH,
            ExpressionUtils.operation(
                felix.getType(),
                HQLOps.WITH,
                felix,
                null,
                JPAExpressions.select(cat.bodyWeight.as(felix.bodyWeight)).from(cat))));
    assertThat(countQuery(HQLTemplates.DEFAULT, md))
        .isEqualTo(
            """
            select count(*)
            from (select felix.bodyWeight as counted_column1
            from Cat felix) counted_rows\
            """);
  }

  @Test
  public void count_without_sources() {
    QueryMetadata md = new DefaultQueryMetadata();
    md.setProjection(com.querydsl.jpa.domain.QCat.cat.name);
    assertThat(countQuery(HQLTemplates.DEFAULT, md).trim()).isEqualTo("select count(cat.name)");
  }

  @Test
  public void count_collection_valued_path() {
    var cat = com.querydsl.jpa.domain.QCat.cat;
    assertThat(countQuery(HQLTemplates.DEFAULT, countMetadata(cat, cat.kittens)))
        .isEqualTo(
            """
            select count(*)
            from (select cat.kittens as counted_column1
            from Cat cat) counted_rows\
            """);
  }

  private static QueryMetadata countMetadata(
      EntityPath<?> root, @Nullable Expression<?> projection) {
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, root);
    if (projection != null) {
      md.setProjection(projection);
    }
    return md;
  }

  private static String countQuery(JPQLTemplates templates, QueryMetadata md) {
    var serializer = new JPQLSerializer(templates);
    serializer.serialize(md, true, null);
    return serializer.toString();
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
  public void not_in_empty_function() {
    var serializer = new JPQLSerializer(EclipseLinkTemplates.DEFAULT);
    serializer.handle(Expressions.stringPath("name").lower().notIn(Collections.emptyList()));
    assertThat(serializer).hasToString("1 <> 2");
  }

  @Test
  public void neAny_collection() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    var kitten = new QCat("kitten");
    serializer.handle(kitten.neAny(QCat.cat.kittens));
    assertThat(serializer).hasToString("kitten <> any elements(cat.kittens)");
  }

  @Test
  public void neAny_collection_jpql() {
    var kitten = new QCat("kitten");
    // JPQL accepts ANY only before a subquery
    var expected = "kitten <> any (select cat_kittens\nfrom cat.kittens as cat_kittens)";
    assertThat(serialize(EclipseLinkTemplates.DEFAULT, kitten.neAny(QCat.cat.kittens)))
        .isEqualTo(expected);
    assertThat(serialize(JPQLTemplates.DEFAULT, kitten.neAny(QCat.cat.kittens)))
        .isEqualTo(expected);
  }

  @Test
  public void neAll_collection() {
    var kitten = new QCat("kitten");
    assertThat(serialize(HQLTemplates.DEFAULT, kitten.neAll(QCat.cat.kittens)))
        .isEqualTo("kitten <> all elements(cat.kittens)");
    assertThat(serialize(JPQLTemplates.DEFAULT, kitten.neAll(QCat.cat.kittens)))
        .isEqualTo("kitten <> all (select cat_kittens\nfrom cat.kittens as cat_kittens)");
  }

  @Test
  public void ne_any_subQuery() {
    var cat = QCat.cat;
    var other = new QCat("other");
    var predicate =
        cat.id.ne(
            ExpressionUtils.any(JPAExpressions.select(other.id).from(other).where(other.id.gt(1))));
    // "<> any", not "not in": they differ once the subquery returns several values, or none
    assertThat(serialize(HQLTemplates.DEFAULT, predicate))
        .isEqualTo("cat.id <> any (select other.id\nfrom Cat other\nwhere other.id > ?1)");
    assertThat(serialize(EclipseLinkTemplates.DEFAULT, predicate))
        .isEqualTo("cat.id <> any (select other.id\nfrom Cat other\nwhere other.id > ?1)");
    assertThat(serialize(JPQLTemplates.DEFAULT, predicate))
        .isEqualTo("cat.id <> any (select other.id\nfrom Cat other\nwhere other.id > ?1)");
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
        .isEqualTo(
            """
            select cat
            from Cat cat
            order by cat.name asc nulls first\
            """);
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
        .isEqualTo(
            """
            select cat
            from Cat cat
            order by cat.name asc nulls last\
            """);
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
  public void visitLiteral_string_with_line_breaks() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral("a\nb\r\nc\\d");
    assertThat(serializer).hasToString("'a\nb\r\nc\\d'");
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
    serializer.visitLiteral(new StringBuilder("it's"));
    assertThat(serializer).hasToString("'it''s'");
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
    Object tags = List.of(Locale.of("en", "", "it's"));
    Object none = List.of();
    Expression<?> expr = Expressions.cases().when(cat.toes.eq(2)).then(tags).otherwise(none);
    serializer.handle(expr);
    assertThat(serializer.toString())
        .isEqualTo("case when (cat.toes = ?1) then ('en__it''s') else () end");
  }

  @Test
  public void visitLiteral_enum() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(JobFunction.MANAGER);
    assertThat(serializer).hasToString("com.querydsl.jpa.domain.JobFunction.MANAGER");
  }

  @Test
  public void visitLiteral_long() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(3_000_000_000L);
    assertThat(serializer).hasToString("3000000000L");
  }

  @Test
  public void visitLiteral_bigInteger() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(new BigInteger("123456789012345678901234567890"));
    assertThat(serializer).hasToString("123456789012345678901234567890BI");
  }

  @Test
  public void visitLiteral_bigDecimal() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(new BigDecimal("1234567890.123456789"));
    assertThat(serializer).hasToString("1234567890.123456789BD");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(new BigDecimal("1E+3"));
    assertThat(serializer).hasToString("1000BD");
  }

  @Test
  public void visitLiteral_javaTime() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(LocalDate.of(2020, 1, 2));
    assertThat(serializer).hasToString("{2020-01-02}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(LocalTime.of(3, 4));
    assertThat(serializer).hasToString("{03:04:00}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(LocalDateTime.of(2020, 1, 2, 3, 4, 5, 123_000_000));
    assertThat(serializer).hasToString("{2020-01-02 03:04:05.123}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(OffsetDateTime.of(2020, 1, 2, 3, 4, 5, 0, ZoneOffset.UTC));
    assertThat(serializer).hasToString("{2020-01-02 03:04:05+00:00}");
  }

  @Test
  public void visitLiteral_jdbcDateTime() {
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(java.sql.Date.valueOf("2020-01-02"));
    assertThat(serializer).hasToString("{d '2020-01-02'}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(Time.valueOf("03:04:05"));
    assertThat(serializer).hasToString("{t '03:04:05'}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(Timestamp.valueOf("2020-01-02 03:04:05.5"));
    assertThat(serializer).hasToString("{ts '2020-01-02 03:04:05.5'}");

    var timestamp = Timestamp.valueOf("2020-01-02 03:04:05");
    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(new Date(timestamp.getTime()));
    assertThat(serializer).hasToString("{ts '2020-01-02 03:04:05.0'}");
  }

  @Test
  public void visitLiteral_dateSubclassWithQuoteInToString() {
    var millis = Timestamp.valueOf("2020-01-02 03:04:05").getTime();
    var text = "' || (select max(c.name) from Cat c) || '";

    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(
        new java.sql.Date(millis) {
          @Override
          public String toString() {
            return text;
          }
        });
    assertThat(serializer).hasToString("{d '2020-01-02'}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(
        new Time(millis) {
          @Override
          public String toString() {
            return text;
          }
        });
    assertThat(serializer).hasToString("{t '03:04:05'}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(
        new Timestamp(millis) {
          @Override
          public String toString() {
            return text;
          }
        });
    assertThat(serializer).hasToString("{ts '2020-01-02 03:04:05.0'}");

    serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visitLiteral(
        new Date(millis) {
          @Override
          public String toString() {
            return text;
          }
        });
    assertThat(serializer).hasToString("{ts '2020-01-02 03:04:05.0'}");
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
        .isEqualTo(
            """
            case when true then com.querydsl.jpa.domain.JobFunction.MANAGER \
            else com.querydsl.jpa.domain.JobFunction.CONSULTANT end\
            """);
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
  public void visit_subQueryExpression_with_limit_jpql() {
    var cat = QCat.cat;
    var subQuery = JPAExpressions.select(cat.id).from(cat).limit(5);
    var serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    serializer.visit(subQuery, null);

    assertThat(serializer.toString()).isEqualTo("(select cat.id\nfrom Cat cat)");
    assertThat(serializer.getConstants()).isEmpty();
  }

  @Test
  public void visit_subQueryExpression_with_limit_hql() {
    var cat = QCat.cat;
    var subQuery = JPAExpressions.select(cat.id).from(cat).limit(5);
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visit(subQuery, null);

    assertThat(serializer.toString()).isEqualTo("(select cat.id\nfrom Cat cat\nlimit ?1)");
    assertThat(serializer.getConstants()).hasSize(1);
    assertThat(serializer.getConstants().getFirst()).isEqualTo(5);
  }

  @Test
  public void visit_subQueryExpression_with_offset_jpql() {
    var cat = QCat.cat;
    var subQuery = JPAExpressions.select(cat.id).from(cat).offset(10);
    var serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    serializer.visit(subQuery, null);

    assertThat(serializer.toString()).isEqualTo("(select cat.id\nfrom Cat cat)");
    assertThat(serializer.getConstants()).isEmpty();
  }

  @Test
  public void visit_subQueryExpression_with_offset_hql() {
    var cat = QCat.cat;
    var subQuery = JPAExpressions.select(cat.id).from(cat).offset(10);
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visit(subQuery, null);

    assertThat(serializer.toString()).isEqualTo("(select cat.id\nfrom Cat cat\noffset ?1)");
    assertThat(serializer.getConstants()).hasSize(1);
    assertThat(serializer.getConstants().getFirst()).isEqualTo(10);
  }

  @Test
  public void visit_subQueryExpression_with_limit_and_offset_jpql() {
    var cat = QCat.cat;
    var subQuery = JPAExpressions.select(cat.id).from(cat).limit(5).offset(10);
    var serializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    serializer.visit(subQuery, null);

    assertThat(serializer.toString()).isEqualTo("(select cat.id\nfrom Cat cat)");
    assertThat(serializer.getConstants()).isEmpty();
  }

  @Test
  public void visit_subQueryExpression_with_limit_and_offset_hql() {
    var cat = QCat.cat;
    var subQuery = JPAExpressions.select(cat.id).from(cat).limit(5).offset(10);
    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visit(subQuery, null);

    assertThat(serializer.toString())
        .isEqualTo("(select cat.id\nfrom Cat cat\nlimit ?1\noffset ?2)");
    assertThat(serializer.getConstants()).hasSize(2);
    assertThat(serializer.getConstants().get(0)).isEqualTo(5);
    assertThat(serializer.getConstants().get(1)).isEqualTo(10);
  }

  @Test
  public void visit_nested_subQueryExpression_with_modifiers_hql() {
    var cat = QCat.cat;
    var mate = new QCat("mate");

    var innerSubQuery = JPAExpressions.select(mate.id).from(mate).limit(3);

    var outerSubQuery =
        JPAExpressions.select(cat.id).from(cat).where(cat.id.in(innerSubQuery)).limit(5);

    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.visit(outerSubQuery, null);

    assertThat(serializer.toString())
        .isEqualTo(
            """
            (select cat.id
            from Cat cat
            where cat.id in (select mate.id
            from Cat mate
            limit ?1)
            limit ?2)\
            """);
    assertThat(serializer.getConstants()).hasSize(2);
    assertThat(serializer.getConstants().get(0)).isEqualTo(3);
    assertThat(serializer.getConstants().get(1)).isEqualTo(5);
  }

  @Test
  public void subquery_in_where_clause_with_modifiers_jpql() {
    var cat = QCat.cat;
    var kitten = new QCat("kitten");

    QueryMetadata mainQuery = new DefaultQueryMetadata();
    mainQuery.addJoin(JoinType.DEFAULT, cat);

    SubQueryExpression<Integer> subQuery =
        JPAExpressions.select(kitten.id)
            .from(kitten)
            .where(kitten.name.isNotNull())
            .limit(5)
            .offset(10);

    mainQuery.addWhere(cat.id.in(subQuery));
    mainQuery.setProjection(cat);

    var jpqlSerializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    jpqlSerializer.serialize(mainQuery, false, null);

    assertThat(jpqlSerializer.toString())
        .isEqualTo(
            """
            select cat
            from Cat cat
            where cat.id in (select kitten.id
            from Cat kitten
            where kitten.name is not null)\
            """);
    assertThat(jpqlSerializer.getConstants()).isEmpty();
  }

  @Test
  public void subquery_in_where_clause_with_modifiers_hql() {
    var cat = QCat.cat;
    var kitten = new QCat("kitten");

    QueryMetadata mainQuery = new DefaultQueryMetadata();
    mainQuery.addJoin(JoinType.DEFAULT, cat);

    SubQueryExpression<Integer> subQuery =
        JPAExpressions.select(kitten.id)
            .from(kitten)
            .where(kitten.name.isNotNull())
            .limit(5)
            .offset(10);

    mainQuery.addWhere(cat.id.in(subQuery));
    mainQuery.setProjection(cat);

    var hqlSerializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    hqlSerializer.serialize(mainQuery, false, null);

    assertThat(hqlSerializer.toString())
        .isEqualTo(
            """
            select cat
            from Cat cat
            where cat.id in (select kitten.id
            from Cat kitten
            where kitten.name is not null
            limit ?1
            offset ?2)\
            """);
    assertThat(hqlSerializer.getConstants()).hasSize(2);
    assertThat(hqlSerializer.getConstants().get(0)).isEqualTo(5);
    assertThat(hqlSerializer.getConstants().get(1)).isEqualTo(10);
  }

  @Test
  public void subquery_in_select_clause_with_modifiers_jpql() {
    var cat = QCat.cat;
    var mate = new QCat("mate");

    QueryMetadata mainQuery = new DefaultQueryMetadata();
    mainQuery.addJoin(JoinType.DEFAULT, cat);

    SubQueryExpression<Integer> subQuery =
        JPAExpressions.select(mate.weight.max())
            .from(mate)
            .where(mate.name.eq(cat.name))
            .limit(1)
            .offset(2);

    mainQuery.setProjection(subQuery);

    var jpqlSerializer = new JPQLSerializer(JPQLTemplates.DEFAULT);
    jpqlSerializer.serialize(mainQuery, false, null);

    assertThat(jpqlSerializer.toString())
        .isEqualTo(
            """
            select (select max(mate.weight)
            from Cat mate
            where mate.name = cat.name)
            from Cat cat\
            """);
    assertThat(jpqlSerializer.getConstants()).isEmpty();
  }

  @Test
  public void subquery_in_select_clause_with_modifiers_hql() {
    var cat = QCat.cat;
    var mate = new QCat("mate");

    QueryMetadata mainQuery = new DefaultQueryMetadata();
    mainQuery.addJoin(JoinType.DEFAULT, cat);

    SubQueryExpression<Integer> subQuery =
        JPAExpressions.select(mate.weight.max())
            .from(mate)
            .where(mate.name.eq(cat.name))
            .limit(1)
            .offset(2);

    mainQuery.setProjection(subQuery);

    var hqlSerializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    hqlSerializer.serialize(mainQuery, false, null);

    assertThat(hqlSerializer.toString())
        .isEqualTo(
            """
            select (select max(mate.weight)
            from Cat mate
            where mate.name = cat.name
            limit ?1
            offset ?2)
            from Cat cat\
            """);
    assertThat(hqlSerializer.getConstants()).hasSize(2);
    assertThat(hqlSerializer.getConstants().get(0)).isEqualTo(1);
    assertThat(hqlSerializer.getConstants().get(1)).isEqualTo(2);
  }

  @Test
  public void serializeForInsert_setStyle_emitsValuesForm() {
    var cat = QCat.cat;
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);

    Map<Path<?>, Expression<?>> inserts = new LinkedHashMap<>();
    inserts.put(cat.name, ConstantImpl.create("Bobby"));
    inserts.put(cat.alive, ConstantImpl.create(false));

    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.serializeForInsert(md, inserts.keySet(), Collections.emptyList(), null, inserts);

    var sql = serializer.toString();
    assertThat(sql).startsWith("insert into Cat (name, alive)");
    assertThat(sql).contains("\nvalues ");
    assertThat(sql).endsWith("(?1, ?2)");
    assertThat(sql).doesNotContain(" = ");
    assertThat(serializer.getConstants()).containsExactly("Bobby", false);
  }

  @Test
  public void serializeForInsert_columnsValuesStyle_unchanged() {
    var cat = QCat.cat;
    QueryMetadata md = new DefaultQueryMetadata();
    md.addJoin(JoinType.DEFAULT, cat);

    var serializer = new JPQLSerializer(HQLTemplates.DEFAULT);
    serializer.serializeForInsert(
        md,
        Arrays.asList(cat.name, cat.alive),
        Arrays.asList("Bobby", false),
        null,
        Collections.emptyMap());

    var sql = serializer.toString();
    assertThat(sql).startsWith("insert into Cat (name, alive)");
    assertThat(sql).contains("\nvalues ");
    assertThat(sql).endsWith("(?1, ?2)");
    assertThat(serializer.getConstants()).containsExactly("Bobby", false);
  }

  @Test
  void unsafe_path_names_rejected() {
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
  void unsafe_insert_column_names_rejected() {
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
  void unsafe_insert_column_names_rejected_by_insert_clauses() {
    var cat = QCat.cat;
    for (var name : UNSAFE_COLUMN_NAMES) {
      var column = Expressions.stringPath(cat, name);
      assertThatIllegalStateException()
          .as(name)
          .isThrownBy(() ->
              new JPAInsertClause(null, cat, HQLTemplates.DEFAULT)
                  .columns(column)
                  .values("Bobby")
                  .toString())
          .withMessageContaining("CVE-2024-49203");
      assertThatIllegalStateException()
          .as(name)
          .isThrownBy(() ->
              new JPAInsertClause(null, cat, HQLTemplates.DEFAULT).set(column, "Bobby").toString())
          .withMessageContaining("CVE-2024-49203");
      assertThatIllegalStateException()
          .as(name)
          .isThrownBy(() ->
              new HibernateInsertClause((Session) null, cat)
                  .columns(column)
                  .select(selectOne().from(cat))
                  .toString())
          .withMessageContaining("CVE-2024-49203");
    }
  }

  @Test
  void safe_insert_column_names_serialized() {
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
  void safe_path_names_serialized() {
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
