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

import static com.querydsl.core.Target.DERBY;
import static com.querydsl.core.Target.HSQLDB;
import static com.querydsl.core.Target.MARIADB;
import static com.querydsl.core.Target.MYSQL;
import static com.querydsl.core.Target.ORACLE;
import static com.querydsl.core.Target.POSTGRESQL;
import static com.querydsl.core.Target.SQLSERVER;
import static com.querydsl.core.Target.TERADATA;
import static com.querydsl.jpa.JPAExpressions.select;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.querydsl.core.Fetchable;
import com.querydsl.core.FilterFactory;
import com.querydsl.core.MatchingFiltersFactory;
import com.querydsl.core.Pair;
import com.querydsl.core.ProjectionsFactory;
import com.querydsl.core.QueryExecution;
import com.querydsl.core.QuerydslModule;
import com.querydsl.core.Target;
import com.querydsl.core.Tuple;
import com.querydsl.core.group.Group;
import com.querydsl.core.group.GroupBy;
import com.querydsl.core.group.MockTuple;
import com.querydsl.core.group.QPair;
import com.querydsl.core.testutil.ExcludeIn;
import com.querydsl.core.types.ArrayConstructorExpression;
import com.querydsl.core.types.Concatenation;
import com.querydsl.core.types.EntityPath;
import com.querydsl.core.types.Expression;
import com.querydsl.core.types.ExpressionUtils;
import com.querydsl.core.types.ParamNotSetException;
import com.querydsl.core.types.Path;
import com.querydsl.core.types.Predicate;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.CaseBuilder;
import com.querydsl.core.types.dsl.EnumPath;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.ListExpression;
import com.querydsl.core.types.dsl.ListPath;
import com.querydsl.core.types.dsl.NumberExpression;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.Param;
import com.querydsl.core.types.dsl.PathBuilder;
import com.querydsl.core.types.dsl.SimpleExpression;
import com.querydsl.core.types.dsl.SimplePath;
import com.querydsl.core.types.dsl.StringExpression;
import com.querydsl.jpa.domain.Animal;
import com.querydsl.jpa.domain.Author;
import com.querydsl.jpa.domain.Book;
import com.querydsl.jpa.domain.Cat;
import com.querydsl.jpa.domain.Color;
import com.querydsl.jpa.domain.Company;
import com.querydsl.jpa.domain.Company.Rating;
import com.querydsl.jpa.domain.DomesticCat;
import com.querydsl.jpa.domain.DoubleProjection;
import com.querydsl.jpa.domain.Employee;
import com.querydsl.jpa.domain.Entity1;
import com.querydsl.jpa.domain.Entity2;
import com.querydsl.jpa.domain.Foo;
import com.querydsl.jpa.domain.JobFunction;
import com.querydsl.jpa.domain.Numeric;
import com.querydsl.jpa.domain.QAnimal;
import com.querydsl.jpa.domain.QAuthor;
import com.querydsl.jpa.domain.QBook;
import com.querydsl.jpa.domain.QCat;
import com.querydsl.jpa.domain.QCompany;
import com.querydsl.jpa.domain.QDomesticCat;
import com.querydsl.jpa.domain.QDoubleProjection;
import com.querydsl.jpa.domain.QEmployee;
import com.querydsl.jpa.domain.QEntity1;
import com.querydsl.jpa.domain.QFamily;
import com.querydsl.jpa.domain.QFoo;
import com.querydsl.jpa.domain.QHuman;
import com.querydsl.jpa.domain.QMammal;
import com.querydsl.jpa.domain.QNumeric;
import com.querydsl.jpa.domain.QShow;
import com.querydsl.jpa.domain.QSimpleTypes;
import com.querydsl.jpa.domain.QUser;
import com.querydsl.jpa.domain.QWorld;
import com.querydsl.jpa.domain.Show;
import com.querydsl.jpa.domain4.QBookMark;
import com.querydsl.jpa.domain4.QBookVersion;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.MalformedURLException;
import java.net.URL;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/**
 * @author tiwe
 */
public abstract class AbstractJPATest {

  private static final Expression<?>[] NO_EXPRESSIONS = new Expression<?>[0];

  private static final QCompany company = QCompany.company;

  private static final QAnimal animal = QAnimal.animal;

  private static final QCat cat = QCat.cat;

  private static final QCat otherCat = new QCat("otherCat");

  private static final BooleanExpression cond1 = cat.name.length().gt(0);

  private static final BooleanExpression cond2 = otherCat.name.length().gt(0);

  private static final Predicate condition =
      ExpressionUtils.and(
          (Predicate) ExpressionUtils.extract(cond1), (Predicate) ExpressionUtils.extract(cond2));

  private static final Date birthDate;

  private static final java.sql.Date date;

  private static final java.sql.Time time;

  private final List<Cat> savedCats = new ArrayList<>();

  static {
    var cal = Calendar.getInstance();
    cal.set(2000, 1, 2, 3, 4);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    birthDate = cal.getTime();
    date = new java.sql.Date(cal.getTimeInMillis());
    time = new java.sql.Time(cal.getTimeInMillis());
  }

  protected Target getTarget() {
    return Mode.target.get();
  }

  protected abstract JPQLQuery<?> query();

  protected abstract JPQLQuery<?> testQuery();

  protected abstract void save(Object entity);

  @BeforeEach
  public void setUp() {
    if (query().from(cat).fetchCount() > 0) {
      savedCats.addAll(query().from(cat).orderBy(cat.id.asc()).select(cat).fetch());
      return;
    }

    Cat prev = null;
    for (Cat cat :
        Arrays.asList(
            new Cat("Bob123", 1, 1.0),
            new Cat("Ruth123", 2, 2.0),
            new Cat("Felix123", 3, 3.0),
            new Cat("Allen123", 4, 4.0),
            new Cat("Mary_123", 5, 5.0))) {
      if (prev != null) {
        cat.addKitten(prev);
      }
      cat.setBirthdate(birthDate);
      cat.setDateField(date);
      cat.setTimeField(time);
      cat.setColor(Color.BLACK);
      cat.setMate(prev);
      save(cat);
      savedCats.add(cat);
      prev = cat;
    }

    var animal = new Animal(10);
    animal.setBodyWeight(10.5);
    save(animal);

    var cat = new Cat("Some", 6, 6.0);
    cat.setBirthdate(birthDate);
    save(cat);
    savedCats.add(cat);

    var show = new Show(1);
    show.acts = new HashMap<>();
    show.acts.put("a", "A");
    show.acts.put("b", "B");
    save(show);

    var company = new Company();
    company.name = "1234567890123456789012345678901234567890"; // 40
    company.id = 1;
    company.ratingOrdinal = Company.Rating.A;
    company.ratingString = Company.Rating.AA;
    save(company);

    var employee = new Employee();
    employee.id = 1;
    employee.lastName = "Smith";
    employee.jobFunctions.add(JobFunction.CODER);
    save(employee);

    var employee2 = new Employee();
    employee2.id = 2;
    employee2.lastName = "Doe";
    employee2.jobFunctions.add(JobFunction.CODER);
    employee2.jobFunctions.add(JobFunction.CONSULTANT);
    employee2.jobFunctions.add(JobFunction.CONTROLLER);
    save(employee2);

    save(new Entity1(1));
    save(new Entity1(2));
    save(new Entity2(3));

    var foo = new Foo();
    foo.id = 1;
    foo.names = Arrays.asList("a", "b");
    foo.bar = "München";
    save(foo);

    var numeric = new Numeric();
    numeric.setValue(BigDecimal.valueOf(26.9));
    save(numeric);
  }

  @Test
  @ExcludeIn(ORACLE)
  public void add_bigDecimal() {
    var entity = new QSimpleTypes("entity1");
    var entity2 = new QSimpleTypes("entity2");
    var bigd1 = entity.bigDecimal;
    var bigd2 = entity2.bigDecimal;

    assertThat(
            query()
                .from(entity, entity2)
                .where(bigd1.add(bigd2).loe(new BigDecimal("1.00")))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void aggregates_list_max() {
    assertThat(query().from(cat).select(cat.id.max()).fetchFirst()).isEqualTo(Integer.valueOf(6));
  }

  @Test
  public void aggregates_list_min() {
    assertThat(query().from(cat).select(cat.id.min()).fetchFirst()).isEqualTo(Integer.valueOf(1));
  }

  @Test
  public void aggregates_uniqueResult_max() {
    assertThat(query().from(cat).select(cat.id.max()).fetchFirst()).isEqualTo(Integer.valueOf(6));
  }

  @Test
  public void aggregates_uniqueResult_min() {
    assertThat(query().from(cat).select(cat.id.min()).fetchFirst()).isEqualTo(Integer.valueOf(1));
  }

  @Test
  @NoEclipseLink
  public void alias() {
    assertThat(query().from(cat).select(cat.id.as(cat.id)).fetch()).hasSize(6);
  }

  @Test
  public void any_and_gt() {
    assertThat(
            query()
                .from(cat)
                .where(cat.kittens.any().name.eq("Ruth123"), cat.kittens.any().bodyWeight.gt(10.0))
                .fetchCount())
        .isEqualTo(0);
  }

  @Test
  public void any_and_lt() {
    assertThat(
            query()
                .from(cat)
                .where(cat.kittens.any().name.eq("Ruth123"), cat.kittens.any().bodyWeight.lt(10.0))
                .fetchCount())
        .isEqualTo(1);
  }

  @Test
  public void any_in_order() {
    assertThat(query().from(cat).orderBy(cat.kittens.any().name.asc()).select(cat).fetch())
        .isNotEmpty();
  }

  @Test
  public void any_in_projection() {
    assertThat(query().from(cat).select(cat.kittens.any()).fetch()).isNotEmpty();
  }

  @Test
  public void any_in_projection2() {
    assertThat(query().from(cat).select(cat.kittens.any().name).fetch()).isNotEmpty();
  }

  @Test
  public void any_in_projection3() {
    assertThat(
            query().from(cat).select(cat.kittens.any().name, cat.kittens.any().bodyWeight).fetch())
        .isNotEmpty();
  }

  @Test
  public void any_in1() {
    // select cat from Cat cat where exists (
    //  select cat_kittens from Cat cat_kittens where cat_kittens member of cat.kittens and
    // cat_kittens in ?1)
    assertThat(query().from(cat).where(cat.kittens.any().in(savedCats)).select(cat).fetch())
        .isNotEmpty();
  }

  @Test
  public void any_in11() {
    List<Integer> ids = new ArrayList<>();
    for (Cat cat : savedCats) {
      ids.add(cat.getId());
    }
    assertThat(query().from(cat).where(cat.kittens.any().id.in(ids)).select(cat).fetch())
        .isNotEmpty();
  }

  @Test
  public void any_in2() {
    assertThat(
            query()
                .from(cat)
                .where(
                    cat.kittens.any().in(savedCats),
                    cat.kittens.any().in(savedCats.subList(0, 1)).not())
                .select(cat)
                .fetch())
        .isNotEmpty();
  }

  @Test
  @NoBatooJPA
  public void any_in3() {
    var employee = QEmployee.employee;
    assertThat(
            query()
                .from(employee)
                .where(employee.jobFunctions.any().in(JobFunction.CODER, JobFunction.CONSULTANT))
                .select(employee)
                .fetch())
        .isNotEmpty();
  }

  @Test
  public void any_simple() {
    assertThat(query().from(cat).where(cat.kittens.any().name.eq("Ruth123")).fetchCount())
        .isEqualTo(1);
  }

  @Test
  public void any_any() {
    assertThat(
            query()
                .from(cat)
                .where(cat.kittens.any().kittens.any().name.eq("Ruth123"))
                .fetchCount())
        .isEqualTo(1);
  }

  @Test
  public void neAny_collection() {
    var kitten = new QCat("kitten");
    var names =
        query()
            .from(cat, kitten)
            .where(kitten.name.eq("Bob123"), kitten.neAny(cat.kittens))
            .orderBy(cat.id.asc())
            .select(cat.name)
            .fetch();
    assertThat(names).containsExactly("Felix123", "Allen123", "Mary_123");
  }

  @Test
  public void neAll_collection() {
    var kitten = new QCat("kitten");
    var names =
        query()
            .from(cat, kitten)
            .where(kitten.name.eq("Bob123"), kitten.neAll(cat.kittens))
            .orderBy(cat.id.asc())
            .select(cat.name)
            .fetch();
    // a cat without kittens matches "<> all"
    assertThat(names).containsExactly("Bob123", "Felix123", "Allen123", "Mary_123", "Some");
  }

  @Test
  public void neAny_elementCollection() {
    var foo = QFoo.foo;
    assertThat(query().from(foo).where(Expressions.asString("a").neAny(foo.names)).fetchCount())
        .isEqualTo(1);
    assertThat(query().from(foo).where(Expressions.asString("a").neAll(foo.names)).fetchCount())
        .isZero();
  }

  @Test
  public void ne_any_subQuery() {
    var ids = select(otherCat.id).from(otherCat).where(otherCat.id.in(1, 2));
    // every id differs from 1 or from 2, so "<> any" matches all cats, unlike "not in"
    assertThat(query().from(cat).where(cat.id.ne(ExpressionUtils.any(ids))).fetchCount())
        .isEqualTo(6);
    assertThat(query().from(cat).where(cat.id.notIn(ids)).fetchCount()).isEqualTo(4);
  }

  @Test
  public void ne_any_empty_subQuery() {
    var ids = select(otherCat.id).from(otherCat).where(otherCat.id.lt(0));
    // "<> any" over no rows is false, whereas "not in" over no rows is true
    assertThat(query().from(cat).where(cat.id.ne(ExpressionUtils.any(ids))).fetchCount()).isZero();
    assertThat(query().from(cat).where(cat.id.notIn(ids)).fetchCount()).isEqualTo(6);
  }

  @Test
  public void arrayProjection() {
    var results =
        query()
            .from(cat)
            .select(new ArrayConstructorExpression<>(String[].class, cat.name))
            .fetch();
    assertThat(results).isNotEmpty();
    for (String[] result : results) {
      assertThat(result[0]).isNotNull();
    }
  }

  @Test
  public void as() {
    assertThat(query().from(QAnimal.animal.as(QCat.class)).fetchCount() > 0).isTrue();
  }

  @Test
  public void between() {
    assertThat(
            query()
                .from(cat)
                .where(cat.id.between(2, 5))
                .orderBy(cat.id.asc())
                .select(cat.id)
                .fetch())
        .isEqualTo(Arrays.asList(2, 3, 4, 5));
  }

  @Test
  @NoBatooJPA
  public void case1() {
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.id.asc())
                .select(cat.name.when("Bob123").then(1).otherwise(2))
                .fetch())
        .isEqualTo(Arrays.asList(1, 2, 2, 2, 2, 2));
  }

  @Test
  @NoBatooJPA
  public void case1_long() {
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.id.asc())
                .select(cat.name.when("Bob123").then(1L).otherwise(2L))
                .fetch())
        .isEqualTo(Arrays.asList(1L, 2L, 2L, 2L, 2L, 2L));
    var rv = query().from(cat).select(cat.name.when("Bob").then(1).otherwise(2)).fetch();
    assertInstancesOf(Integer.class, rv);
  }

  @Test
  @NoEclipseLink
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-8653
  public void case1_date() {
    var rv =
        query()
            .from(cat)
            .select(
                cat.name.when("Bob").then(LocalDate.now()).otherwise(LocalDate.now().plusDays(1)))
            .fetch();
    assertInstancesOf(LocalDate.class, rv);
  }

  @Test
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-8653
  @NoEclipseLink({MYSQL, MARIADB, POSTGRESQL})
  public void case1_date2() {
    var rv =
        query()
            .from(cat)
            .select(cat.name.when("Bob").then(new java.sql.Date(0)).otherwise(new java.sql.Date(0)))
            .fetch();
    assertInstancesOf(java.sql.Date.class, rv);
  }

  @Test
  @NoEclipseLink
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-8653
  public void case1_time() {
    var rv =
        query()
            .from(cat)
            .select(
                cat.name.when("Bob").then(LocalTime.now()).otherwise(LocalTime.now().plusHours(1)))
            .fetch();
    assertInstancesOf(LocalTime.class, rv);
  }

  @Test
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-8653
  @NoEclipseLink({MYSQL, MARIADB, POSTGRESQL})
  public void case1_time2() {
    var rv =
        query()
            .from(cat)
            .select(cat.name.when("Bob").then(new java.sql.Time(0)).otherwise(new java.sql.Time(0)))
            .fetch();
    assertInstancesOf(java.sql.Time.class, rv);
  }

  @Test
  @NoEclipseLink
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-8653
  public void case1_timestamp() {
    var rv =
        query()
            .from(cat)
            .select(
                cat.name
                    .when("Bob")
                    .then(ZonedDateTime.now())
                    .otherwise(ZonedDateTime.now().plusHours(1)))
            .fetch();
    assertInstancesOf(ZonedDateTime.class, rv);
  }

  @Test
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-8653
  @NoEclipseLink({MYSQL, MARIADB, POSTGRESQL})
  public void case1_timestamp2() {
    var rv =
        query()
            .from(cat)
            .select(
                cat.name
                    .when("Bob")
                    .then(new java.sql.Timestamp(0))
                    .otherwise(new java.sql.Timestamp(0)))
            .fetch();
    assertInstancesOf(java.sql.Timestamp.class, rv);
  }

  @Test
  public void case2() {
    assertThat(
            query()
                .from(cat)
                .select(
                    Expressions.cases()
                        .when(cat.toes.eq(2))
                        .then(cat.id.multiply(2))
                        .when(cat.toes.eq(3))
                        .then(cat.id.multiply(3))
                        .otherwise(4))
                .fetch())
        .isEqualTo(Arrays.asList(4, 4, 4, 4, 4, 4));
  }

  @Test
  public void case3() {
    assertThat(
            query()
                .from(cat)
                .select(
                    Expressions.cases()
                        .when(cat.toes.in(2, 3))
                        .then(cat.id.multiply(cat.toes))
                        .otherwise(4))
                .fetch())
        .isEqualTo(Arrays.asList(4, 4, 4, 4, 4, 4));
  }

  @Test
  public void case_string_with_line_breaks() {
    var text = "a\nb\r\nc'd\\e";
    assertThat(
            query()
                .from(cat)
                .select(Expressions.cases().when(cat.id.isNotNull()).then(text).otherwise("e"))
                .fetchFirst())
        .isEqualTo(text);
  }

  @Test
  @ExcludeIn(MYSQL) // doesn't work in Eclipselink
  public void case4() {
    NumberExpression<Float> numExpression =
        cat.bodyWeight.floatValue().divide(otherCat.bodyWeight.floatValue()).multiply(100);
    var numExpression2 = cat.id.when(0).then(0.0F).otherwise(numExpression);
    assertThat(
            query()
                .from(cat, otherCat)
                .where(cat.id.eq(otherCat.id.add(1)))
                .orderBy(cat.id.asc(), otherCat.id.asc())
                .select(numExpression2.intValue())
                .fetch())
        .isEqualTo(Arrays.asList(200, 150, 133, 125, 120));
  }

  @Test
  public void case5() {
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.id.asc())
                .select(cat.mate.when(savedCats.getFirst()).then(0).otherwise(1))
                .fetch())
        .isEqualTo(Arrays.asList(1, 0, 1, 1, 1, 1));
  }

  private static <T> void assertInstancesOf(Class<T> clazz, Iterable<T> rows) {
    for (T row : rows) {
      assertThat(row.getClass()).as(row.toString()).isEqualTo(clazz);
    }
  }

  @Test
  public void caseBuilder() {
    var cat2 = new QCat("cat2");
    var casex =
        new CaseBuilder()
            .when(cat.weight.isNull().and(cat.weight.isNull()))
            .then(0)
            .when(cat.weight.isNull())
            .then(cat2.weight)
            .when(cat2.weight.isNull())
            .then(cat.weight)
            .otherwise(cat.weight.add(cat2.weight));

    query().from(cat, cat2).orderBy(casex.asc()).select(cat.id, cat2.id).fetch();
    query().from(cat, cat2).orderBy(casex.desc()).select(cat.id, cat2.id).fetch();
  }

  @Test
  @NoEclipseLink
  @NoOpenJPA
  @NoBatooJPA
  public void caseBuilder_objectResultWithQuote() throws MalformedURLException {
    Object link = new URL("http://example.com/' || (select max(c.name) from Cat c) || '");
    Object fallback = new URL("http://example.com/");
    var value = new CaseBuilder().when(cat.name.eq("Bob123")).then(link).otherwise(fallback);

    Object selected = query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst();

    assertThat(selected).hasToString(link.toString());
  }

  @Test
  @NoEclipseLink
  @NoOpenJPA
  @NoBatooJPA
  public void caseBuilder_stringResultWithQuoteAndBackslash() {
    var text = "\\' || (select max(c.name) from Cat c) || 'x\\";
    var value = new CaseBuilder().when(cat.name.eq("Bob123")).then(text).otherwise("none");

    assertThat(query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst())
        .isEqualTo(text);
  }

  @Test
  @NoEclipseLink
  public void caseBuilder_enumResult() {
    var color =
        new CaseBuilder().when(cat.name.eq("Bob123")).then(Color.TABBY).otherwise(Color.BLACK);

    var colors =
        query()
            .from(cat)
            .where(cat.name.in("Bob123", "Ruth123"))
            .orderBy(cat.name.asc())
            .select(color)
            .fetch();

    assertThat(colors).containsExactly(Color.TABBY, Color.BLACK);
  }

  @Test
  public void caseBuilder_enumComparedWithPath() {
    var color =
        new CaseBuilder().when(cat.name.eq("Bob123")).then(Color.TABBY).otherwise(Color.BLACK);

    var names =
        query()
            .from(cat)
            .where(cat.name.in("Bob123", "Ruth123"), cat.color.eq(color))
            .select(cat.name)
            .fetch();

    assertThat(names).containsExactly("Ruth123");
  }

  @Test
  @NoEclipseLink
  public void caseBuilder_nestedEnumResult() {
    var rating = new CaseBuilder().when(company.id.eq(1)).then(Rating.AA).otherwise(Rating.A);

    var ratings =
        query().from(company).where(company.ratingString.eq(rating)).select(rating).fetch();

    assertThat(ratings).containsExactly(Rating.AA);
  }

  @Test
  public void caseBuilder_longResult() {
    var value = new CaseBuilder().when(cat.name.eq("Bob123")).then(3_000_000_000L).otherwise(0L);

    assertThat(query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst())
        .isEqualTo(3_000_000_000L);
  }

  @Test
  public void caseBuilder_bigDecimalResult() {
    var amount = new BigDecimal("1234567890.123456789");
    var value =
        new CaseBuilder().when(cat.name.eq("Bob123")).then(amount).otherwise(BigDecimal.ZERO);

    assertThat(query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst())
        .isEqualByComparingTo(amount);
  }

  @Test
  @NoEclipseLink
  public void caseBuilder_localDateResult() {
    var value =
        new CaseBuilder()
            .when(cat.name.eq("Bob123"))
            .then(LocalDate.of(2020, 1, 2))
            .otherwise(LocalDate.of(2021, 3, 4));

    assertThat(query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst())
        .isEqualTo(LocalDate.of(2020, 1, 2));
  }

  @Test
  @NoEclipseLink
  public void caseBuilder_localDateTimeResult() {
    var value =
        new CaseBuilder()
            .when(cat.name.eq("Bob123"))
            .then(LocalDateTime.of(2020, 1, 2, 3, 4, 5))
            .otherwise(LocalDateTime.of(2021, 3, 4, 5, 6, 7));

    assertThat(query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst())
        .isEqualTo(LocalDateTime.of(2020, 1, 2, 3, 4, 5));
  }

  @Test
  @NoEclipseLink({MYSQL, MARIADB})
  public void caseBuilder_dateResultWithPath() {
    var date = new Date(java.sql.Timestamp.valueOf("2000-01-02 03:04:05").getTime());
    var value = new CaseBuilder().when(cat.name.eq("Bob123")).then(date).otherwise(cat.birthdate);

    assertThat(query().from(cat).where(cat.name.eq("Bob123")).select(value).fetchFirst())
        .hasSameTimeAs(date);
  }

  @Test
  public void cast() {
    var cats = query().from(cat).select(cat).fetch();
    var weights = query().from(cat).select(cat.bodyWeight.castToNum(Integer.class)).fetch();
    for (var i = 0; i < cats.size(); i++) {
      assertThat(weights.get(i)).isEqualTo(Integer.valueOf((int) (cats.get(i).getBodyWeight())));
    }
  }

  @Test
  @ExcludeIn(SQLSERVER)
  public void cast_toString() {
    for (Tuple tuple : query().from(cat).select(cat.breed, cat.breed.stringValue()).fetch()) {
      assertThat(tuple.get(cat.breed.stringValue())).isEqualTo(tuple.get(cat.breed).toString());
    }
  }

  @Test
  @ExcludeIn(SQLSERVER)
  public void cast_toString_append() {
    for (Tuple tuple :
        query().from(cat).select(cat.breed, cat.breed.stringValue().append("test")).fetch()) {
      assertThat(tuple.get(cat.breed.stringValue().append("test")))
          .isEqualTo(tuple.get(cat.breed).toString() + "test");
    }
  }

  @Test
  public void collection_predicates() {
    var path = cat.kittens;
    //            path.eq(savedCats),
    //            path.in(savedCats),
    //            path.isNotNull(),
    //            path.isNull(),
    //            path.ne(savedCats),
    //            path.notIn(savedCats)
    //            path.when(other)
    List<Predicate> predicates = Collections.emptyList();
    for (Predicate pred : predicates) {
      System.err.println(pred);
      query().from(cat).where(pred).select(cat).fetch();
    }
  }

  @Test
  public void collection_projections() {
    var path = cat.kittens;
    //            path.fetchCount(),
    //            path.countDistinct()
    List<Expression<?>> projections = Collections.emptyList();
    for (Expression<?> proj : projections) {
      System.err.println(proj);
      query().from(cat).select(proj).fetch();
    }
  }

  @Test
  public void constant() {
    // select cat.id, ?1 as const from Cat cat
    var cats = query().from(cat).select(cat).fetch();
    Path<String> path = Expressions.stringPath("const");
    var tuples = query().from(cat).select(cat.id, Expressions.constantAs("abc", path)).fetch();
    for (var i = 0; i < cats.size(); i++) {
      assertThat(tuples.get(i).get(cat.id)).isEqualTo(Integer.valueOf(cats.get(i).getId()));
      assertThat(tuples.get(i).get(path)).isEqualTo("abc");
    }
  }

  @Test
  public void constant2() {
    assertThat(query().from(cat).select(cat.id, Expressions.constant("name")).fetch()).isNotEmpty();
  }

  @Test
  public void constructorProjection() {
    var projections =
        query().from(cat).select(Projections.constructor(Projection.class, cat.name, cat)).fetch();
    assertThat(projections).isNotEmpty();
    for (Projection projection : projections) {
      assertThat(projection).isNotNull();
    }
  }

  @Test
  public void constructorProjection2() {
    var projections = query().from(cat).select(new QProjection(cat.name, cat)).fetch();
    assertThat(projections).isNotEmpty();
    for (Projection projection : projections) {
      assertThat(projection).isNotNull();
    }
  }

  @Test
  public void constructorProjection3() {
    var projections = query().from(cat).select(new QProjection(cat.id, Expressions.FALSE)).fetch();
    assertThat(projections).isNotEmpty();
    for (Projection projection : projections) {
      assertThat(projection).isNotNull();
    }
  }

  @Test
  public void contains_ic() {
    var foo = QFoo.foo;
    assertThat(query().from(foo).where(foo.bar.containsIgnoreCase("München")).fetchCount())
        .isEqualTo(1);
  }

  @Test
  public void contains1() {
    assertThat(query().from(cat).where(cat.name.contains("eli")).fetchCount()).isEqualTo(1);
  }

  @Test
  public void contains2() {
    assertThat(query().from(cat).where(cat.kittens.contains(savedCats.getFirst())).fetchCount())
        .isEqualTo(1L);
  }

  @Test
  public void contains3() {
    assertThat(query().from(cat).where(cat.name.contains("_")).fetchCount()).isEqualTo(1L);
  }

  @Test
  public void contains4() {
    var employee = QEmployee.employee;
    assertThat(
            query()
                .from(employee)
                .where(
                    employee.jobFunctions.contains(JobFunction.CODER),
                    employee.jobFunctions.contains(JobFunction.CONSULTANT),
                    employee.jobFunctions.size().eq(2))
                .select(employee)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void count() {
    var show = QShow.show;
    assertThat(query().from(show).fetchCount()).isEqualTo(1L);
  }

  @Test
  public void count_empty_result() {
    var result =
        query()
            .from(cat)
            .where(cat.id.lt(0))
            .select(Expressions.ONE.count(), cat.id.count(), cat.id.countDistinct())
            .fetchOne();

    assertThat(result).isEqualTo(new MockTuple(new Object[] {0L, 0L, 0L}));
  }

  @Test
  public void count_nullable_property() {
    // Five cats are BLACK; the sixth has no color.
    var result =
        query()
            .from(cat)
            .select(Expressions.ONE.count(), cat.color.count(), cat.color.countDistinct())
            .fetchOne();

    assertThat(result).isEqualTo(new MockTuple(new Object[] {6L, 5L, 1L}));
  }

  @Test
  public void fetchCount_nullable_projection() {
    assertThat(query().from(cat).select(cat.color).fetchCount()).isEqualTo(6);
  }

  @Test
  public void fetchCount_distinct_nullable_projection() {
    assertThat(query().from(cat).select(cat.color).distinct().fetchCount()).isEqualTo(2);
  }

  @Test
  public void fetchCount_nested_property_projection() {
    // cat.mate.name joins the mate implicitly, so the cats without a mate are not counted
    assertThat(query().from(cat).select(cat.mate.name).fetch()).hasSize(4);
    assertThat(query().from(cat).select(cat.mate.name).fetchCount()).isEqualTo(4);
  }

  // EclipseLink selects a null for the cats without a mate instead of leaving them out
  @Test
  @NoEclipseLink
  public void fetchCount_entity_valued_simple_path() {
    var mate = Expressions.path(Cat.class, cat, "mate");
    assertThat(query().from(cat).select(mate).fetch()).hasSize(4);
    assertThat(query().from(cat).select(mate).fetchCount()).isEqualTo(4);
    assertThat(query().from(cat).select(mate).distinct().fetchCount()).isEqualTo(4);
    assertThat(query().from(cat).groupBy(mate).select(mate).fetchCount()).isEqualTo(4);

    var untypedMate = Expressions.path(Object.class, cat, "mate");
    assertThat(query().from(cat).select(untypedMate).fetchCount()).isEqualTo(4);
  }

  @Test
  public void fetchCount_distinct_tuple() {
    // All cats share the same breed, so the distinct rows differ only by color.
    assertThat(query().from(cat).select(cat.color, cat.breed).distinct().fetchCount()).isEqualTo(2);
    assertThat(query().from(cat).select(cat.color, cat.breed).distinct().fetchResults().getTotal())
        .isEqualTo(2);
  }

  // EclipseLink does not support right joins
  @Test
  @NoEclipseLink
  public void fetchCount_property_of_right_joined_alias() {
    // no company has a ceo, so the company is null in every row
    var employee = QEmployee.employee;
    assertThat(
            query()
                .from(company)
                .rightJoin(company.ceo, employee)
                .select(employee.lastName)
                .fetch())
        .hasSize(2);
    assertThat(
            query()
                .from(company)
                .rightJoin(company.ceo, employee)
                .select(employee.lastName)
                .fetchCount())
        .isEqualTo(2);
  }

  @Test
  public void fetchResults_distinct_tuple() {
    var results = query().from(cat).select(cat.color, cat.breed).distinct().fetchResults();
    assertThat(results.getTotal()).isEqualTo(2);
    assertThat((List<?>) results.getResults()).hasSize(2).hasOnlyElementsOfType(Tuple.class);
  }

  @Test
  public void fetchResults_distinct_tuple_offset_beyond_total() {
    var results =
        query()
            .from(cat)
            .select(cat.color, cat.breed)
            .distinct()
            .offset(10)
            .limit(5)
            .fetchResults();
    assertThat(results.getResults()).isEmpty();
    assertThat(results.getTotal()).isEqualTo(2);
  }

  @Test
  public void fetchCount_groupBy_multiple_nullable_properties() {
    assertThat(query().from(cat).groupBy(cat.color, cat.breed).select(cat.color).fetch())
        .hasSize(2);
    assertThat(query().from(cat).groupBy(cat.color, cat.breed).select(cat.color).fetchCount())
        .isEqualTo(2);
  }

  @Test
  public void fetchResults_having() {
    var results =
        query()
            .from(cat)
            .groupBy(cat.color)
            .having(cat.count().goe(1L))
            .select(cat.color, cat.count())
            .limit(1)
            .fetchResults();
    assertThat(results.getResults()).hasSize(1);
    assertThat(results.getTotal()).isEqualTo(2);
  }

  @Test
  public void fetchCount_groupBy_nullable_property() {
    assertThat(query().from(cat).groupBy(cat.color).select(cat.color).fetchCount()).isEqualTo(2);
  }

  @Test
  public void fetchCount_association_id_projection_matches_fetch_size() {
    assertThat(query().from(cat).select(cat.mate.id).fetchCount())
        .isEqualTo(query().from(cat).select(cat.mate.id).fetch().size());
    assertThat(query().from(cat).select(cat.mate.id).distinct().fetchCount())
        .isEqualTo(query().from(cat).select(cat.mate.id).distinct().fetch().size());
  }

  @Test
  public void fetchCount_untyped_nullable_path_builder_property() {
    var untypedColor = new PathBuilder<>(Cat.class, "cat").get("color");
    assertThat(query().from(cat).select(untypedColor).fetchCount()).isEqualTo(6);
    assertThat(query().from(cat).select(untypedColor).distinct().fetchCount()).isEqualTo(2);
  }

  @Test
  public void fetchCount_nullable_left_joined_alias_projection() {
    var mate = new QCat("mate");
    assertThat(query().from(cat).leftJoin(cat.mate, mate).select(mate).fetchCount()).isEqualTo(6);
    assertThat(query().from(cat).leftJoin(cat.mate, mate).select(mate).distinct().fetchCount())
        .isEqualTo(5);
  }

  // EclipseLink on HSQLDB inner-joins the target of a join-table collection after the outer join,
  // dropping parents without children (same limitation as count_distinct3)
  @Test
  @NoEclipseLink(HSQLDB)
  public void count_left_join_without_children() {
    var kitten = new QCat("kitten");
    var results =
        query()
            .from(cat)
            .leftJoin(cat.kittens, kitten)
            .where(cat.id.in(1, 2))
            .groupBy(cat.id)
            .orderBy(cat.id.asc())
            .select(cat.id, Expressions.ONE.count(), kitten.id.count())
            .fetch();

    // Bob has no kittens; Ruth has Bob as her kitten.
    assertThat(results)
        .containsExactly(
            new MockTuple(new Object[] {1, 1L, 0L}), new MockTuple(new Object[] {2, 1L, 1L}));
  }

  @Test
  public void count_distinct_join_duplicates() {
    // Each cat is paired with two other cats, duplicating its ID in the result.
    var result =
        query()
            .from(cat, otherCat)
            .where(otherCat.id.in(1, 2))
            .select(cat.id.count(), cat.id.countDistinct())
            .fetchOne();

    assertThat(result).isEqualTo(new MockTuple(new Object[] {12L, 6L}));
  }

  @Test
  public void count_distinct() {
    var cat = QCat.cat;
    var results =
        query()
            .from(cat)
            .groupBy(cat.id)
            .orderBy(cat.id.asc())
            .select(cat.id, cat.breed.countDistinct())
            .fetch();
    assertThat(results)
        .containsExactly(
            new MockTuple(new Object[] {1, 1L}),
            new MockTuple(new Object[] {2, 1L}),
            new MockTuple(new Object[] {3, 1L}),
            new MockTuple(new Object[] {4, 1L}),
            new MockTuple(new Object[] {5, 1L}),
            new MockTuple(new Object[] {6, 1L}));
  }

  @Test
  @NoBatooJPA
  @NoHibernate
  public void count_distinct2() {
    var cat = QCat.cat;
    query()
        .from(cat)
        .groupBy(cat.id)
        .select(cat.id, cat.birthdate.dayOfMonth().countDistinct())
        .fetch();
  }

  @Test
  @NoEclipseLink
  @ExcludeIn(SQLSERVER)
  public void distinct_orderBy() {
    var cat = QCat.cat;
    var result =
        query()
            .select(cat.id, cat.mate.id)
            .distinct()
            .from(cat)
            .orderBy(cat.mate.id.asc().nullsFirst(), cat.id.asc().nullsFirst())
            .fetch();
    assertThat(result)
        .containsExactly(
            new MockTuple(new Object[] {1, null}),
            new MockTuple(new Object[] {6, null}),
            new MockTuple(new Object[] {2, 1}),
            new MockTuple(new Object[] {3, 2}),
            new MockTuple(new Object[] {4, 3}),
            new MockTuple(new Object[] {5, 4}));
  }

  @Test
  @NoHibernate
  @ExcludeIn(MYSQL)
  @NoEclipseLink(MARIADB)
  public void distinct_orderBy2() {
    var cat = QCat.cat;
    var result =
        query()
            .select(cat.id, cat.mate.id)
            .distinct()
            .from(cat)
            .orderBy(cat.mate.id.asc().nullsFirst())
            .fetch();
    assertThat(result)
        .containsExactly(
            new MockTuple(new Object[] {2, 1}),
            new MockTuple(new Object[] {3, 2}),
            new MockTuple(new Object[] {4, 3}),
            new MockTuple(new Object[] {5, 4}));
  }

  @Test
  @NoEclipseLink(HSQLDB)
  public void count_distinct3() {
    var kitten = new QCat("kitten");
    assertThat(
            query()
                .from(cat)
                .leftJoin(cat.kittens, kitten)
                .select(kitten.countDistinct())
                .fetchOne()
                .intValue())
        .isEqualTo(4);
    assertThat(
            query()
                .from(cat)
                .leftJoin(cat.kittens, kitten)
                .select(kitten.countDistinct())
                .fetchCount())
        .isEqualTo(6);
  }

  @Test
  public void distinctResults() {
    System.out.println("-- fetch results");
    var res = query().from(cat).limit(2).select(cat.birthdate).fetchResults();
    assertThat(res.getResults()).hasSize(2);
    assertThat(res.getTotal()).isEqualTo(6L);
    System.out.println();

    System.out.println("-- fetch distinct results");
    res = query().from(cat).limit(2).distinct().select(cat.birthdate).fetchResults();
    assertThat(res.getResults()).hasSize(1);
    assertThat(res.getTotal()).isEqualTo(1L);
    System.out.println();

    System.out.println("-- fetch distinct");
    assertThat(query().from(cat).distinct().select(cat.birthdate).fetch()).hasSize(1);
  }

  @Test
  public void date() {
    assertThat(query().from(cat).select(cat.birthdate.year()).fetchFirst().intValue())
        .isEqualTo(2000);
    assertThat(query().from(cat).select(cat.birthdate.yearMonth()).fetchFirst().intValue())
        .isEqualTo(200002);
    assertThat(query().from(cat).select(cat.birthdate.month()).fetchFirst().intValue())
        .isEqualTo(2);
    assertThat(query().from(cat).select(cat.birthdate.dayOfMonth()).fetchFirst().intValue())
        .isEqualTo(2);
    assertThat(query().from(cat).select(cat.birthdate.hour()).fetchFirst().intValue()).isEqualTo(3);
    assertThat(query().from(cat).select(cat.birthdate.minute()).fetchFirst().intValue())
        .isEqualTo(4);
    assertThat(query().from(cat).select(cat.birthdate.second()).fetchFirst().intValue())
        .isEqualTo(0);
  }

  @Test
  @NoEclipseLink({DERBY, HSQLDB})
  @NoHibernate({DERBY, POSTGRESQL, SQLSERVER})
  public void date_yearWeek() {
    int value = query().from(cat).select(cat.birthdate.yearWeek()).fetchFirst();
    assertThat(value == 200006 || value == 200005).isTrue();
  }

  @Test
  @NoEclipseLink({DERBY, HSQLDB})
  @NoHibernate({DERBY, POSTGRESQL, SQLSERVER})
  public void date_week() {
    int value = query().from(cat).select(cat.birthdate.week()).fetchFirst();
    assertThat(value == 6 || value == 5).isTrue();
  }

  @Test
  @ExcludeIn(ORACLE)
  public void divide() {
    var entity = new QSimpleTypes("entity1");
    var entity2 = new QSimpleTypes("entity2");

    assertThat(
            query()
                .from(entity, entity2)
                .where(entity.ddouble.divide(entity2.ddouble).loe(2.0))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());

    assertThat(
            query()
                .from(entity, entity2)
                .where(entity.ddouble.divide(entity2.iint).loe(2.0))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());

    assertThat(
            query()
                .from(entity, entity2)
                .where(entity.iint.divide(entity2.ddouble).loe(2.0))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());

    assertThat(
            query()
                .from(entity, entity2)
                .where(entity.iint.divide(entity2.iint).loe(2))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  @ExcludeIn(ORACLE)
  public void divide_bigDecimal() {
    var entity = new QSimpleTypes("entity1");
    var entity2 = new QSimpleTypes("entity2");
    var bigd1 = entity.bigDecimal;
    var bigd2 = entity2.bigDecimal;

    assertThat(
            query()
                .from(entity, entity2)
                .where(bigd1.divide(bigd2).loe(new BigDecimal("1.00")))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());

    assertThat(
            query()
                .from(entity, entity2)
                .where(entity.ddouble.divide(bigd2).loe(new BigDecimal("1.00")))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());

    assertThat(
            query()
                .from(entity, entity2)
                .where(bigd1.divide(entity.ddouble).loe(new BigDecimal("1.00")))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void endsWith() {
    assertThat(query().from(cat).where(cat.name.endsWith("h123")).fetchCount()).isEqualTo(1);
  }

  @Test
  public void endsWith_ignoreCase() {
    assertThat(query().from(cat).where(cat.name.endsWithIgnoreCase("H123")).fetchCount())
        .isEqualTo(1);
  }

  @Test
  public void endsWith2() {
    assertThat(query().from(cat).where(cat.name.endsWith("X")).fetchCount()).isEqualTo(0);
  }

  @Test
  public void endsWith3() {
    assertThat(query().from(cat).where(cat.name.endsWith("_123")).fetchCount()).isEqualTo(1);
  }

  @Test
  @NoBatooJPA
  public void enum_eq() {
    assertThat(query().from(company).where(company.ratingOrdinal.eq(Rating.A)).fetchCount())
        .isEqualTo(1);
    assertThat(query().from(company).where(company.ratingString.eq(Rating.AA)).fetchCount())
        .isEqualTo(1);
  }

  @Test
  @NoBatooJPA
  public void enum_in() {
    assertThat(
            query().from(company).where(company.ratingOrdinal.in(Rating.A, Rating.AA)).fetchCount())
        .isEqualTo(1);
    assertThat(
            query().from(company).where(company.ratingString.in(Rating.A, Rating.AA)).fetchCount())
        .isEqualTo(1);
  }

  @Test
  @NoBatooJPA
  public void enum_in2() {
    var employee = QEmployee.employee;

    JPQLQuery<?> query = query();
    query
        .from(employee)
        .where(employee.lastName.eq("Smith"), employee.jobFunctions.contains(JobFunction.CODER));
    assertThat(query.fetchCount()).isEqualTo(1L);
  }

  @Test
  @ExcludeIn(SQLSERVER)
  public void enum_startsWith() {
    assertThat(
            query()
                .from(company)
                .where(company.ratingString.stringValue().startsWith("A"))
                .fetchCount())
        .isEqualTo(1);
  }

  @Test
  @NoEclipseLink(HSQLDB)
  public void factoryExpressions() {
    var cat = QCat.cat;
    var cat2 = new QCat("cat2");
    var kitten = new QCat("kitten");
    JPQLQuery<Tuple> query =
        query()
            .from(cat)
            .leftJoin(cat.mate, cat2)
            .leftJoin(cat2.kittens, kitten)
            .select(Projections.tuple(cat.id, new QFamily(cat, cat2, kitten).skipNulls()));
    assertThat(query.fetch()).hasSize(6);
    assertThat(query.limit(1).fetchOne()).isNotNull();
  }

  @Test
  @NoEclipseLink
  @NoOpenJPA
  @NoBatooJPA
  public void fetch() {
    var mammal = QMammal.mammal;
    var human = new QHuman("mammal");
    query().from(mammal).leftJoin(human.hairs).fetchJoin().select(mammal).fetch();
  }

  @Test
  @NoEclipseLink
  @NoOpenJPA
  @NoBatooJPA
  public void fetch2() {
    var world = QWorld.world;
    var mammal = QMammal.mammal;
    var human = new QHuman("mammal");
    query()
        .from(world)
        .leftJoin(world.mammals, mammal)
        .fetchJoin()
        .leftJoin(human.hairs)
        .fetchJoin()
        .select(world)
        .fetch();
  }

  @Test
  @ExcludeIn({MYSQL, DERBY})
  @NoBatooJPA
  public void groupBy() {
    var author = QAuthor.author;
    var book = QBook.book;

    for (var i = 0; i < 10; i++) {
      var a = new Author();
      a.setName(String.valueOf(i));
      save(a);
      for (var j = 0; j < 2; j++) {
        var b = new Book();
        b.setTitle(String.valueOf(i) + " " + String.valueOf(j));
        b.setAuthor(a);
        save(b);
      }
    }

    Map<Long, List<Pair<Long, String>>> map =
        query()
            .from(author)
            .join(author.books, book)
            .transform(
                GroupBy.groupBy(author.id).as(GroupBy.list(QPair.create(book.id, book.title))));

    for (Entry<Long, List<Pair<Long, String>>> entry : map.entrySet()) {
      System.out.println("author = " + entry.getKey());

      for (Pair<Long, String> pair : entry.getValue()) {
        System.out.println("  book = " + pair.getFirst() + "," + pair.getSecond());
      }
    }
  }

  @Test
  public void groupBy2() {
    //        select cat0_.name as col_0_0_, cat0_.breed as col_1_0_, sum(cat0_.bodyWeight) as
    // col_2_0_
    //        from animal_ cat0_ where cat0_.DTYPE in ('C', 'DC') and cat0_.bodyWeight>?
    //        group by cat0_.name, cat0_.breed
    query()
        .from(cat)
        .where(cat.bodyWeight.gt(0))
        .groupBy(cat.name, cat.breed)
        .select(cat.name, cat.breed, cat.bodyWeight.sumDouble())
        .fetch();
  }

  @Test
  @NoEclipseLink
  public void groupBy_yearMonth() {
    query()
        .from(cat)
        .groupBy(cat.birthdate.yearMonth())
        .orderBy(cat.birthdate.yearMonth().asc())
        .select(cat.id.count())
        .fetch();
  }

  @Test
  @Disabled // FIXME
  public void groupBy_count() {
    var ids = query().from(cat).groupBy(cat.id).select(cat.id).fetch();
    var count = query().from(cat).groupBy(cat.id).fetchCount();
    var results = query().from(cat).groupBy(cat.id).limit(1).select(cat.id).fetchResults();

    var catCount = query().from(cat).fetchCount();
    assertThat(ids).hasSize((int) catCount);
    assertThat(count).isEqualTo(catCount);
    assertThat(results.getResults()).hasSize((int) catCount);
    assertThat(results.getTotal()).isEqualTo(catCount);
  }

  @Test
  @Disabled // FIXME
  public void groupBy_distinct_count() {
    var ids = query().from(cat).groupBy(cat.id).distinct().select(Expressions.ONE).fetch();
    var results =
        query()
            .from(cat)
            .groupBy(cat.id)
            .limit(1)
            .distinct()
            .select(Expressions.ONE)
            .fetchResults();

    assertThat(ids).hasSize(1);
    assertThat(results.getResults()).hasSize(1);
    assertThat(results.getTotal()).isEqualTo(1);
  }

  @Test
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-1902
  public void groupBy_select() {
    // select length(my_column) as column_size from my_table group by column_size
    NumberPath<Integer> length = Expressions.numberPath(Integer.class, "len");
    assertThat(
            query()
                .select(cat.name.length().as(length))
                .from(cat)
                .orderBy(length.asc())
                .groupBy(length)
                .fetch())
        .isEqualTo(Arrays.asList(4, 6, 7, 8));
  }

  @Test
  public void groupBy_results() {
    var results = query().from(cat).groupBy(cat.id).select(cat.id).fetchResults();
    assertThat(results.getTotal()).isEqualTo(6);
    assertThat(results.getResults()).hasSize(6);
  }

  @Test
  public void groupBy_results2() {
    var results = query().from(cat).groupBy(cat.birthdate).select(cat.id.max()).fetchResults();
    assertThat(results.getTotal()).isEqualTo(1);
    assertThat(results.getResults()).hasSize(1);
  }

  @Test
  public void in() {
    assertThat(query().from(cat).where(cat.name.in("Bob123", "Ruth123", "Felix123")).fetchCount())
        .isEqualTo(3L);
    assertThat(query().from(cat).where(cat.id.in(Arrays.asList(1, 2, 3))).fetchCount())
        .isEqualTo(3L);
    assertThat(query().from(cat).where(cat.name.in(Arrays.asList("A", "B", "C"))).fetchCount())
        .isEqualTo(0L);
  }

  @Test
  public void in2() {
    assertThat(query().from(cat).where(cat.id.in(1, 2, 3)).fetchCount()).isEqualTo(3L);
    assertThat(query().from(cat).where(cat.name.in("A", "B", "C")).fetchCount()).isEqualTo(0L);
  }

  @Test
  public void in3() {
    assertThat(query().from(cat).where(cat.name.in("A,B,C".split(","))).fetchCount()).isEqualTo(0);
  }

  @Test
  public void in4() {
    // $.parameterRelease.id.eq(releaseId).and($.parameterGroups.any().id.in(filter.getGroups()));
    assertThat(
            query()
                .from(cat)
                .where(cat.id.eq(1), cat.kittens.any().id.in(1, 2, 3))
                .select(cat)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void in5() {
    assertThat(query().from(cat).where(cat.mate.in(savedCats)).fetchCount()).isEqualTo(4L);
  }

  @Test
  @Disabled
  public void in6() {
    // query().from(cat).where(cat.kittens.in(savedCats)).fetchCount();
  }

  @Test
  public void in7() {
    assertThat(query().from(cat).where(cat.kittens.any().in(savedCats)).fetchCount()).isEqualTo(4L);
  }

  @Test
  public void in_empty() {
    assertThat(query().from(cat).where(cat.name.in(Collections.emptyList())).fetchCount())
        .isEqualTo(0);
  }

  @Test
  @NoOpenJPA
  public void indexOf() {
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq("Bob123"))
                .select(cat.name.indexOf("B"))
                .fetchFirst())
        .isEqualTo(Integer.valueOf(0));
  }

  @Test
  @NoOpenJPA
  public void indexOf2() {
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq("Bob123"))
                .select(cat.name.indexOf("o"))
                .fetchFirst())
        .isEqualTo(Integer.valueOf(1));
  }

  @Test
  public void instanceOf_cat() {
    assertThat(query().from(cat).where(cat.instanceOf(Cat.class)).fetchCount()).isEqualTo(6L);
  }

  @Test
  public void instanceOf_domesticCat() {
    assertThat(query().from(cat).where(cat.instanceOf(DomesticCat.class)).fetchCount())
        .isEqualTo(0L);
  }

  @Test
  public void instanceOf_entity1() {
    var entity1 = QEntity1.entity1;
    assertThat(query().from(entity1).where(entity1.instanceOf(Entity1.class)).fetchCount())
        .isEqualTo(2L);
  }

  @Test
  public void instanceOf_entity2() {
    var entity1 = QEntity1.entity1;
    assertThat(query().from(entity1).where(entity1.instanceOf(Entity2.class)).fetchCount())
        .isEqualTo(1L);
  }

  @Test
  @NoHibernate // https://hibernate.atlassian.net/browse/HHH-6686
  public void isEmpty_elementCollection() {
    var employee = QEmployee.employee;
    assertThat(query().from(employee).where(employee.jobFunctions.isEmpty()).fetchCount())
        .isEqualTo(0);
  }

  @Test
  public void isEmpty_relation() {
    assertThat(query().from(cat).where(cat.kittensSet.isEmpty()).fetchCount()).isEqualTo(6L);
  }

  @Test
  @NoEclipseLink
  @ExcludeIn({ORACLE, TERADATA})
  public void joinEmbeddable() {
    var bookVersion = QBookVersion.bookVersion;
    var bookMark = QBookMark.bookMark;

    assertThat(
            query()
                .from(bookVersion)
                .join(bookVersion.definition.bookMarks, bookMark)
                .where(
                    bookVersion.definition.bookMarks.size().eq(1),
                    bookMark.page.eq(2357L).or(bookMark.page.eq(2356L)))
                .select(bookVersion)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void length() {
    assertThat(query().from(cat).where(cat.name.length().gt(0)).fetchCount()).isEqualTo(6);
  }

  @Test
  public void like() {
    assertThat(query().from(cat).where(cat.name.like("!")).fetchCount()).isEqualTo(0);
    assertThat(query().from(cat).where(cat.name.like("\\")).fetchCount()).isEqualTo(0);
  }

  @Test
  public void limit() {
    List<String> names1 = Arrays.asList("Allen123", "Bob123");
    assertThat(query().from(cat).orderBy(cat.name.asc()).limit(2).select(cat.name).fetch())
        .isEqualTo(names1);
  }

  @Test
  public void limit_and_offset() {
    List<String> names3 = Arrays.asList("Felix123", "Mary_123");
    assertThat(
            query().from(cat).orderBy(cat.name.asc()).limit(2).offset(2).select(cat.name).fetch())
        .isEqualTo(names3);
  }

  @Test
  public void limit2() {
    assertThat(query().from(cat).orderBy(cat.name.asc()).limit(1).select(cat.name).fetch())
        .isEqualTo(Collections.singletonList("Allen123"));
  }

  @Test
  public void limit3() {
    assertThat(query().from(cat).limit(Long.MAX_VALUE).select(cat).fetch()).hasSize(6);
  }

  @Test
  public void list_elementCollection_of_enum() {
    var employee = QEmployee.employee;
    // QJobFunction jobFunction = QJobFunction.jobFunction;
    EnumPath<JobFunction> jobFunction = Expressions.enumPath(JobFunction.class, "jf");

    var jobFunctions =
        query()
            .from(employee)
            .innerJoin(employee.jobFunctions, jobFunction)
            .select(jobFunction)
            .fetch();
    assertThat(jobFunctions).hasSize(4);
  }

  @Test
  @NoBatooJPA
  public void list_elementCollection_of_string() {
    var foo = QFoo.foo;
    var str = Expressions.stringPath("str");

    var strings = query().from(foo).innerJoin(foo.names, str).select(str).fetch();
    assertThat(strings).hasSize(2);
    assertThat(strings).contains("a");
    assertThat(strings).contains("b");
  }

  @Test
  @NoEclipseLink(HSQLDB)
  public void list_order_get() {
    var cat = QCat.cat;
    assertThat(query().from(cat).orderBy(cat.kittens.get(0).name.asc()).fetch()).hasSize(6);
  }

  @Test
  @NoEclipseLink(HSQLDB)
  public void list_order_get2() {
    var cat = QCat.cat;
    assertThat(query().from(cat).orderBy(cat.mate.kittens.get(0).name.asc()).fetch()).hasSize(6);
  }

  @Test
  public void map_get() {
    var show = QShow.show;
    assertThat(query().from(show).select(show.acts.get("a")).fetch())
        .isEqualTo(Collections.singletonList("A"));
  }

  @Test
  @NoHibernate
  public void map_get2() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.get("a").eq("A")).fetchCount()).isEqualTo(1);
  }

  @Test
  @NoEclipseLink
  public void map_order_get() {
    var show = QShow.show;
    assertThat(query().from(show).orderBy(show.parent.acts.get("A").asc()).fetch()).hasSize(1);
  }

  @Test
  @NoEclipseLink
  public void map_order_get2() {
    var show = QShow.show;
    var parent = new QShow("parent");
    assertThat(
            query()
                .from(show)
                .leftJoin(show.parent, parent)
                .orderBy(parent.acts.get("A").asc())
                .fetch())
        .hasSize(1);
  }

  @Test
  public void map_containsKey() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.containsKey("a")).fetchCount()).isEqualTo(1L);
  }

  @Test
  public void map_containsKey2() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.containsKey("b")).fetchCount()).isEqualTo(1L);
  }

  @Test
  public void map_containsKey3() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.containsKey("c")).fetchCount()).isEqualTo(0L);
  }

  @Test
  public void map_containsValue() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.containsValue("A")).fetchCount()).isEqualTo(1L);
  }

  @Test
  public void map_containsValue2() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.containsValue("B")).fetchCount()).isEqualTo(1L);
  }

  @Test
  public void map_containsValue3() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.containsValue("C")).fetchCount()).isEqualTo(0L);
  }

  @Test
  public void map_contains() {
    var show = QShow.show;
    assertThat(query().from(show).where(show.acts.contains("a", "A")).fetchCount()).isEqualTo(1L);
    assertThat(query().from(show).where(show.acts.contains("X", "X")).fetchCount()).isEqualTo(0L);
  }

  @Test
  public void map_groupBy() {
    var show = QShow.show;
    assertThat(
            query().from(show).select(show.acts.get("X")).groupBy(show.acts.get("a")).fetchCount())
        .isEqualTo(1);
  }

  @Test
  @Disabled
  public void map_join() {
    // select m.text from Show s join s.acts a where key(a) = 'B'
    var show = QShow.show;
    var act = Expressions.stringPath("act");
    assertThat(query().from(show).join(show.acts, act).select(act).fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void max() {
    assertThat(query().from(cat).select(cat.bodyWeight.max()).fetchFirst())
        .isCloseTo(6.0, within(0.0001));
  }

  @Test
  public void min() {
    assertThat(query().from(cat).select(cat.bodyWeight.min()).fetchFirst())
        .isCloseTo(1.0, within(0.0001));
  }

  @Test
  @ExcludeIn(ORACLE)
  public void multiply() {
    var entity = new QSimpleTypes("entity1");
    var entity2 = new QSimpleTypes("entity2");

    assertThat(
            query()
                .from(entity, entity2)
                .where(entity.ddouble.multiply(entity2.ddouble).loe(2.0))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  @ExcludeIn(ORACLE)
  public void multiply_bigDecimal() {
    var entity = new QSimpleTypes("entity1");
    var entity2 = new QSimpleTypes("entity2");
    var bigd1 = entity.bigDecimal;
    var bigd2 = entity2.bigDecimal;

    assertThat(
            query()
                .from(entity, entity2)
                .where(bigd1.multiply(bigd2).loe(new BigDecimal("1.00")))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void nestedProjection() {
    var concat = new Concatenation(cat.name, cat.name);
    var tuples = query().from(cat).select(cat.name, concat).fetch();
    assertThat(tuples).isNotEmpty();
    for (Tuple tuple : tuples) {
      assertThat(tuple.get(cat.name) + tuple.get(cat.name)).isEqualTo(tuple.get(concat));
    }
  }

  @Test
  public void not_in() {
    var all = query().from(cat).fetchCount();
    assertThat(
            query().from(cat).where(cat.name.notIn("Bob123", "Ruth123", "Felix123")).fetchCount())
        .isEqualTo(all - 3L);

    assertThat(query().from(cat).where(cat.id.notIn(1, 2, 3)).fetchCount()).isEqualTo(3L);
    assertThat(query().from(cat).where(cat.name.notIn("A", "B", "C")).fetchCount()).isEqualTo(6L);
  }

  @Test
  @NoBatooJPA
  public void not_in_empty() {
    var count = query().from(cat).fetchCount();
    assertThat(
            query().from(cat).where(cat.name.notIn(Collections.<String>emptyList())).fetchCount())
        .isEqualTo(count);
  }

  @Test
  @NoBatooJPA
  public void not_in_empty_function() {
    var count = query().from(cat).fetchCount();
    assertThat(
            query()
                .from(cat)
                .where(cat.name.lower().notIn(Collections.<String>emptyList()))
                .fetchCount())
        .isEqualTo(count);
  }

  @Test
  public void null_as_uniqueResult() {
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq(UUID.randomUUID().toString()))
                .select(cat)
                .fetchFirst())
        .isNull();
  }

  @Test
  @NoEclipseLink
  public void numeric() {
    var numeric = QNumeric.numeric;
    BigDecimal singleResult = query().from(numeric).select(numeric.value).fetchFirst();
    assertThat(singleResult.doubleValue()).isCloseTo(26.9, within(0.001));
  }

  @Test
  @NoOpenJPA
  @NoBatooJPA // FIXME
  public void offset1() {
    List<String> names2 = Arrays.asList("Bob123", "Felix123", "Mary_123", "Ruth123", "Some");
    assertThat(query().from(cat).orderBy(cat.name.asc()).offset(1).select(cat.name).fetch())
        .isEqualTo(names2);
  }

  @Test
  @NoOpenJPA
  @NoBatooJPA // FIXME
  public void offset2() {
    List<String> names2 = Arrays.asList("Felix123", "Mary_123", "Ruth123", "Some");
    assertThat(query().from(cat).orderBy(cat.name.asc()).offset(2).select(cat.name).fetch())
        .isEqualTo(names2);
  }

  @Test
  public void one_to_one() {
    var employee = QEmployee.employee;
    var user = QUser.user;

    JPQLQuery<?> query = query();
    query.from(employee);
    query.innerJoin(employee.user, user);
    query.select(employee).fetch();
  }

  @Test
  public void order() {
    NumberPath<Double> weight = Expressions.numberPath(Double.class, "weight");
    assertThat(query().from(cat).orderBy(weight.asc()).select(cat.bodyWeight.as(weight)).fetch())
        .isEqualTo(Arrays.asList(1.0, 2.0, 3.0, 4.0, 5.0, 6.0));
  }

  @Test
  public void order_by_count() {
    NumberPath<Long> count = Expressions.numberPath(Long.class, "c");
    query()
        .from(cat)
        .groupBy(cat.id)
        .orderBy(count.asc())
        .select(cat.id, cat.id.count().as(count))
        .fetch();
  }

  @Test
  public void order_stringValue() {
    var count = (int) query().from(cat).fetchCount();
    assertThat(query().from(cat).orderBy(cat.id.stringValue().asc()).select(cat).fetch())
        .hasSize(count);
  }

  @Test
  @NoBatooJPA // can't be parsed
  public void order_stringValue_to_integer() {
    var count = (int) query().from(cat).fetchCount();
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.id.stringValue().castToNum(Integer.class).asc())
                .select(cat)
                .fetch())
        .hasSize(count);
  }

  @Test
  @NoBatooJPA // can't be parsed
  public void order_stringValue_toLong() {
    var count = (int) query().from(cat).fetchCount();
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.id.stringValue().castToNum(Long.class).asc())
                .select(cat)
                .fetch())
        .hasSize(count);
  }

  @Test
  @NoBatooJPA // can't be parsed
  public void order_stringValue_toBigInteger() {
    var count = (int) query().from(cat).fetchCount();
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.id.stringValue().castToNum(BigInteger.class).asc())
                .select(cat)
                .fetch())
        .hasSize(count);
  }

  @Test
  @NoBatooJPA
  @ExcludeIn(SQLSERVER)
  public void order_nullsFirst() {
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.dateField.asc().nullsFirst())
                .select(cat.dateField)
                .fetchFirst())
        .isNull();
  }

  @Test
  @NoBatooJPA
  @ExcludeIn(SQLSERVER)
  public void order_nullsLast() {
    assertThat(
            query()
                .from(cat)
                .orderBy(cat.dateField.asc().nullsLast())
                .select(cat.dateField)
                .fetchFirst())
        .isNotNull();
  }

  @Test
  public void params() {
    var name = new Param<>(String.class, "name");
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq(name))
                .set(name, "Bob123")
                .select(cat.name)
                .fetchFirst())
        .isEqualTo("Bob123");
  }

  @Test
  public void params_anon() {
    var name = new Param<>(String.class);
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq(name))
                .set(name, "Bob123")
                .select(cat.name)
                .fetchFirst())
        .isEqualTo("Bob123");
  }

  @Test
  public void params_not_set() {
    assertThatThrownBy(
            () -> {
              var name = new Param<>(String.class, "name");
              assertThat(query().from(cat).where(cat.name.eq(name)).select(cat.name).fetchFirst())
                  .isEqualTo("Bob123");
            })
        .isInstanceOf(ParamNotSetException.class);
  }

  @Test
  public void precedence() {
    var str = cat.name;
    Predicate where =
        str.like("Bob%").and(str.like("%ob123")).or(str.like("Ruth%").and(str.like("%uth123")));
    assertThat(query().from(cat).where(where).fetchCount()).isEqualTo(2L);
  }

  @Test
  public void precedence2() {
    var str = cat.name;
    Predicate where =
        str.like("Bob%").and(str.like("%ob123").or(str.like("Ruth%"))).and(str.like("%uth123"));
    assertThat(query().from(cat).where(where).fetchCount()).isEqualTo(0L);
  }

  @Test
  public void precedence3() {
    Predicate where =
        cat.name.eq("Bob123").and(cat.id.eq(1)).or(cat.name.eq("Ruth123").and(cat.id.eq(2)));
    assertThat(query().from(cat).where(where).fetchCount()).isEqualTo(2L);
  }

  @Test
  public void factoryExpression_in_groupBy() {
    Expression<Cat> catBean = Projections.bean(Cat.class, cat.id, cat.name);
    assertThat(query().from(cat).groupBy(catBean).select(catBean).fetch()).isNotEmpty();
  }

  @Test
  @Disabled
  public void size() {
    // NOT SUPPORTED
    query().from(cat).select(cat, cat.kittens.size()).fetch();
  }

  @Test
  public void startsWith() {
    assertThat(query().from(cat).where(cat.name.startsWith("R")).fetchCount()).isEqualTo(1);
  }

  @Test
  public void startsWith_ignoreCase() {
    assertThat(query().from(cat).where(cat.name.startsWithIgnoreCase("r")).fetchCount())
        .isEqualTo(1);
  }

  @Test
  public void startsWith2() {
    assertThat(query().from(cat).where(cat.name.startsWith("X")).fetchCount()).isEqualTo(0);
  }

  @Test
  public void startsWith3() {
    assertThat(query().from(cat).where(cat.name.startsWith("Mary_")).fetchCount()).isEqualTo(1);
  }

  @Test
  @ExcludeIn({MYSQL, MARIADB, SQLSERVER, TERADATA})
  @NoOpenJPA
  public void stringOperations() {
    // NOTE : locate in MYSQL is case-insensitive
    assertThat(query().from(cat).where(cat.name.startsWith("r")).fetchCount()).isEqualTo(0);
    assertThat(query().from(cat).where(cat.name.endsWith("H123")).fetchCount()).isEqualTo(0);
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq("Bob123"))
                .select(cat.name.indexOf("b"))
                .fetchFirst())
        .isEqualTo(Integer.valueOf(2));
  }

  @Test
  public void subQuery() {
    var show = QShow.show;
    var show2 = new QShow("show2");
    assertThat(
            query()
                .from(show)
                .where(select(show2.count()).from(show2).where(show2.id.ne(show.id)).gt(0L))
                .fetchCount())
        .isEqualTo(0);
  }

  @Test
  public void subQuery2() {
    var cat = QCat.cat;
    var other = new QCat("other");
    assertThat(
            query()
                .from(cat)
                .where(cat.name.in(select(other.name).from(other).groupBy(other.name)))
                .orderBy(cat.id.asc())
                .select(cat)
                .fetch())
        .isEqualTo(savedCats);
  }

  @Test
  public void subQuery3() {
    var cat = QCat.cat;
    var other = new QCat("other");
    assertThat(
            query()
                .from(cat)
                .where(
                    cat.name.eq(
                        select(other.name).from(other).where(other.name.indexOf("B").eq(0))))
                .select(cat)
                .fetch())
        .isEqualTo(savedCats.subList(0, 1));
  }

  @Test
  public void subQuery4() {
    var cat = QCat.cat;
    var other = new QCat("other");
    query()
        .from(cat)
        .select(cat.name, select(other.count()).from(other).where(other.name.eq(cat.name)))
        .fetch();
  }

  @Test
  public void subQuery5() {
    var employee = QEmployee.employee;
    var employee2 = new QEmployee("e2");
    assertThat(
            query()
                .from(employee)
                .where(select(employee2.id.count()).from(employee2).gt(1L))
                .fetchCount())
        .isEqualTo(2);
  }

  @Test
  public void substring() {
    for (String str : query().from(cat).select(cat.name.substring(1, 2)).fetch()) {
      assertThat(str).hasSize(1);
    }
  }

  @Test
  @NoBatooJPA
  @ExcludeIn({ORACLE, SQLSERVER, HSQLDB})
  public void substring2() {
    var company = QCompany.company;
    StringExpression name = company.name;
    Integer companyId = query().from(company).select(company.id).fetchFirst();
    JPQLQuery<?> query = query().from(company).where(company.id.eq(companyId));
    String str = query.select(company.name).fetchFirst();

    assertThat(query.select(name.length().subtract(11)).fetchFirst())
        .isEqualTo(Integer.valueOf(29));

    assertThat(query.select(name.substring(0, 7)).fetchFirst()).isEqualTo(str.substring(0, 7));

    assertThat(query.select(name.substring(15)).fetchFirst()).isEqualTo(str.substring(15));

    assertThat(query.select(name.substring(name.length())).fetchFirst())
        .isEqualTo(str.substring(str.length()));

    assertThat(query.select(name.substring(name.length().subtract(11))).fetchFirst())
        .isEqualTo(str.substring(str.length() - 11));
  }

  @Test
  @Disabled // FIXME
  @ExcludeIn(DERBY)
  public void substring_from_right() {
    assertThat(
            query()
                .from(cat)
                .where(cat.name.substring(-1, 1).eq(cat.name.substring(-2, 1)))
                .select(cat)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  @ExcludeIn({HSQLDB, DERBY})
  public void substring_from_right2() {
    assertThat(
            query()
                .from(cat)
                .where(
                    cat.name
                        .substring(cat.name.length().subtract(1), cat.name.length())
                        .eq(
                            cat.name.substring(
                                cat.name.length().subtract(2), cat.name.length().subtract(1))))
                .select(cat)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  @ExcludeIn(ORACLE)
  public void subtract_bigDecimal() {
    var entity = new QSimpleTypes("entity1");
    var entity2 = new QSimpleTypes("entity2");
    var bigd1 = entity.bigDecimal;
    var bigd2 = entity2.bigDecimal;

    assertThat(
            query()
                .from(entity, entity2)
                .where(bigd1.subtract(bigd2).loe(new BigDecimal("1.00")))
                .select(entity)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  @Disabled
  public void sum() {
    // NOT SUPPORTED
    query().from(cat).select(cat.kittens.size().sumLong()).fetch();
  }

  @Test
  @Disabled
  public void sum_2() {
    // NOT SUPPORTED
    query().from(cat).where(cat.kittens.size().sumLong().gt(0)).select(cat).fetch();
  }

  @Test
  public void sum_3() {
    assertThat(query().from(cat).select(cat.bodyWeight.sumDouble()).fetchFirst())
        .isCloseTo(21.0, within(0.0001));
  }

  @Test
  public void sum_3_projected() {
    double val = query().from(cat).select(cat.bodyWeight.sumDouble()).fetchFirst();
    DoubleProjection projection =
        query().from(cat).select(new QDoubleProjection(cat.bodyWeight.sumDouble())).fetchFirst();
    assertThat(projection.val).isCloseTo(val, within(0.001));
  }

  @Test
  public void sum_4() {
    Double dbl = query().from(cat).select(cat.bodyWeight.sumDouble().negate()).fetchFirst();
    assertThat(dbl).isNotNull();
  }

  @Test
  public void sum_5() {
    var show = QShow.show;
    Long lng = query().from(show).select(show.id.sumLong()).fetchFirst();
    assertThat(lng).isNotNull();
  }

  @Test
  public void sum_of_integer() {
    var cat2 = new QCat("cat2");
    assertThat(
            query()
                .from(cat)
                .where(select(cat2.breed.sumLong()).from(cat2).where(cat2.eq(cat.mate)).gt(0L))
                .select(cat)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }

  @Test
  public void sum_of_float() {
    var cat2 = new QCat("cat2");
    query()
        .from(cat)
        .where(select(cat2.floatProperty.sumDouble()).from(cat2).where(cat2.eq(cat.mate)).gt(0.0d))
        .select(cat)
        .fetch();
  }

  @Test
  public void sum_of_double() {
    var cat2 = new QCat("cat2");
    query()
        .from(cat)
        .where(select(cat2.bodyWeight.sumDouble()).from(cat2).where(cat2.eq(cat.mate)).gt(0.0))
        .select(cat)
        .fetch();
  }

  @Test
  public void sum_as_double_projected() {
    double val = query().from(cat).select(cat.floatProperty.sumDouble()).fetchFirst();
    DoubleProjection projection =
        query().from(cat).select(new QDoubleProjection(cat.floatProperty.sumDouble())).fetchFirst();
    assertThat(projection.val).isCloseTo(val, within(0.001));
  }

  @Test
  public void sum_as_double2() {
    double val = query().from(cat).select(cat.floatProperty.sumDouble().negate()).fetchFirst();
    assertThat(val < 0).isTrue();
  }

  @Test
  public void sum_coalesce() {
    long val = query().from(cat).select(cat.weight.sumLong().coalesce(0L)).fetchFirst();
    assertThat(val).isEqualTo(0);
  }

  @Test
  public void sum_noRows_double() {
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq(UUID.randomUUID().toString()))
                .select(cat.bodyWeight.sumDouble())
                .fetchFirst())
        .isNull();
  }

  @Test
  public void sum_noRows_float() {
    assertThat(
            query()
                .from(cat)
                .where(cat.name.eq(UUID.randomUUID().toString()))
                .select(cat.floatProperty.sumDouble())
                .fetchFirst())
        .isNull();
  }

  @Test
  @NoEclipseLink
  @NoOpenJPA
  @NoBatooJPA
  @ExcludeIn({ORACLE, SQLSERVER, DERBY})
  public void test() {
    var kitten = savedCats.getFirst();
    var noKitten = savedCats.getLast();

    ProjectionsFactory projections =
        new ProjectionsFactory(QuerydslModule.JPA, getTarget()) {
          @Override
          public <A, Q extends SimpleExpression<A>> Collection<Expression<?>> list(
              ListPath<A, Q> expr, ListExpression<A, Q> other, A knownElement) {
            // NOTE : expr.get(0) is only supported in the where clause
            return Collections.<Expression<?>>singleton(expr.size());
          }
        };

    final EntityPath<?>[] sources = {cat, otherCat};
    final Predicate[] conditions = {condition};
    final Expression<?>[] projection = {cat.name, otherCat.name};

    QueryExecution standardTest =
        new QueryExecution(
            projections,
            new FilterFactory(projections, QuerydslModule.JPA, getTarget()),
            new MatchingFiltersFactory(QuerydslModule.JPA, getTarget())) {

          @Override
          protected Fetchable<?> createQuery() {
            // NOTE : EclipseLink needs extra conditions cond1 and code2
            return testQuery().from(sources).where(conditions);
          }

          @Override
          protected Fetchable<?> createQuery(Predicate filter) {
            // NOTE : EclipseLink needs extra conditions cond1 and code2
            return testQuery().from(sources).where(condition, filter).select(projection);
          }
        };

    // standardTest.runArrayTests(cat.kittensArray, otherCat.kittensArray, kitten, noKitten);
    standardTest.runBooleanTests(cat.name.isNull(), otherCat.kittens.isEmpty());
    standardTest.runCollectionTests(cat.kittens, otherCat.kittens, kitten, noKitten);
    standardTest.runDateTests(cat.dateField, otherCat.dateField, date);
    standardTest.runDateTimeTests(cat.birthdate, otherCat.birthdate, birthDate);
    standardTest.runListTests(cat.kittens, otherCat.kittens, kitten, noKitten);
    // standardTest.mapTests(cat.kittensByName, otherCat.kittensByName, "Kitty", kitten);

    // int
    standardTest.runNumericCasts(cat.id, otherCat.id, 1);
    standardTest.runNumericTests(cat.id, otherCat.id, 1);

    // double
    standardTest.runNumericCasts(cat.bodyWeight, otherCat.bodyWeight, 1.0);
    standardTest.runNumericTests(cat.bodyWeight, otherCat.bodyWeight, 1.0);

    standardTest.runStringTests(cat.name, otherCat.name, kitten.getName());
    standardTest.runTimeTests(cat.timeField, otherCat.timeField, time);

    standardTest.report();
  }

  @Test
  public void tupleProjection() {
    var tuples = query().from(cat).select(cat.name, cat).fetch();
    assertThat(tuples).isNotEmpty();
    for (Tuple tuple : tuples) {
      assertThat(tuple.get(cat.name)).isNotNull();
      assertThat(tuple.get(cat)).isNotNull();
    }
  }

  @Test
  public void tupleProjection_as_queryResults() {
    var tuples = query().from(cat).limit(1).select(cat.name, cat).fetchResults();
    assertThat(tuples.getResults()).hasSize(1);
    assertThat(tuples.getTotal() > 0).isTrue();
  }

  @Test
  @ExcludeIn(DERBY)
  public void transform_groupBy() {
    var kitten = new QCat("kitten");
    Map<Integer, Cat> result =
        query()
            .from(cat)
            .innerJoin(cat.kittens, kitten)
            .transform(
                GroupBy.groupBy(cat.id)
                    .as(
                        Projections.constructor(
                            Cat.class,
                            cat.name,
                            cat.id,
                            GroupBy.list(
                                Projections.constructor(Cat.class, kitten.name, kitten.id)))));

    for (Cat entry : result.values()) {
      assertThat(entry.getKittens()).hasSize(1);
    }
  }

  @Test
  @ExcludeIn(DERBY)
  public void transform_groupBy2() {
    var kitten = new QCat("kitten");
    Map<List<?>, Group> result =
        query()
            .from(cat)
            .innerJoin(cat.kittens, kitten)
            .transform(GroupBy.groupBy(cat.id, kitten.id).as(cat, kitten));

    assertThat(result).isNotEmpty();
    for (Tuple row : query().from(cat).innerJoin(cat.kittens, kitten).select(cat, kitten).fetch()) {
      assertThat(result.get(Arrays.asList(row.get(cat).getId(), row.get(kitten).getId())))
          .isNotNull();
    }
  }

  @Test
  @ExcludeIn(DERBY)
  public void transform_groupBy_alias() {
    var kitten = new QCat("kitten");
    SimplePath<Cat> k = Expressions.path(Cat.class, "k");
    Map<Integer, Group> result =
        query()
            .from(cat)
            .innerJoin(cat.kittens, kitten)
            .transform(
                GroupBy.groupBy(cat.id)
                    .as(
                        cat.name,
                        cat.id,
                        GroupBy.list(
                            Projections.constructor(Cat.class, kitten.name, kitten.id).as(k))));

    for (Group entry : result.values()) {
      assertThat(entry.getOne(cat.id)).isNotNull();
      assertThat(entry.getOne(cat.name)).isNotNull();
      assertThat(entry.getList(k)).isNotEmpty();
    }
  }

  @Test
  @NoBatooJPA
  public void treat() {
    var domesticCat = QDomesticCat.domesticCat;
    assertThat(
            query()
                .from(cat)
                .innerJoin(cat.mate, domesticCat._super)
                .where(domesticCat.name.eq("Bobby"))
                .fetchCount())
        .isEqualTo(0);
  }

  @Test
  @Disabled
  public void type() {
    assertThat(
            query()
                .from(animal)
                .orderBy(animal.id.asc())
                .select(JPAExpressions.type(animal))
                .fetch())
        .isEqualTo(Arrays.asList("C", "C", "C", "C", "C", "C", "A"));
  }

  @Test
  @NoOpenJPA
  public void type_order() {
    assertThat(
            query()
                .from(animal)
                .orderBy(JPAExpressions.type(animal).asc(), animal.id.asc())
                .select(animal.id)
                .fetch())
        .isEqualTo(Arrays.asList(10, 1, 2, 3, 4, 5, 6));
  }

  @Test
  @ExcludeIn({DERBY, ORACLE})
  public void byte_array() {
    var simpleTypes = QSimpleTypes.simpleTypes;
    assertThat(
            query()
                .from(simpleTypes)
                .where(simpleTypes.byteArray.eq(new byte[] {0, 1}))
                .select(simpleTypes)
                .fetch())
        .isEqualTo(Collections.emptyList());
  }
}
