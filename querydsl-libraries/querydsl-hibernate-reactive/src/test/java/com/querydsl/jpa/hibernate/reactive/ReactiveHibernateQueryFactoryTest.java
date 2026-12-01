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
package com.querydsl.jpa.hibernate.reactive;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.querydsl.core.NonUniqueResultException;
import com.querydsl.core.types.Ops;
import com.querydsl.core.types.ParamNotSetException;
import com.querydsl.core.types.Projections;
import com.querydsl.core.types.dsl.BooleanExpression;
import com.querydsl.core.types.dsl.Expressions;
import com.querydsl.core.types.dsl.Param;
import com.querydsl.jpa.domain.Cat;
import com.querydsl.jpa.domain.QCat;
import io.smallrye.mutiny.Uni;
import java.util.List;
import java.util.function.Function;
import org.hibernate.reactive.mutiny.Mutiny;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@Tag("com.querydsl.core.testutil.PostgreSQL")
class ReactiveHibernateQueryFactoryTest {

  @RegisterExtension
  static final ReactiveDatabaseExtension database = new ReactiveDatabaseExtension();

  private static final QCat cat = QCat.cat;

  private static final BooleanExpression ours = cat.id.between(1001, 1004);

  private ReactiveHibernateQueryFactory queryFactory;

  public record CatSummary(Integer id, String name) {}

  @BeforeEach
  void setUp() {
    queryFactory = new ReactiveHibernateQueryFactory(database.sessionFactory());
  }

  private static List<Cat> cats() {
    var bob = new Cat("Bob", 1001, 1.0);
    var ruth = new Cat("Ruth", 1002, 2.0);
    var felix = new Cat("Felix", 1003, 2.0);
    var allen = new Cat("Allen", 1004, 3.0);
    bob.addKitten(ruth);
    bob.addKitten(felix);
    return List.of(ruth, felix, allen, bob);
  }

  private <T> T inRolledBackTransaction(Function<Mutiny.Session, Uni<T>> work) {
    return database
        .sessionFactory()
        .withTransaction(
            (session, transaction) -> {
              transaction.markForRollback();
              return session
                  .persistAll(cats().toArray())
                  .call(session::flush)
                  .chain(() -> work.apply(session));
            })
        .await()
        .indefinitely();
  }

  private static <T> Uni<T> uni(Mono<T> mono) {
    return Uni.createFrom().completionStage(mono::toFuture);
  }

  @Test
  void fetch_emits_rows_as_flux() {
    var names =
        inRolledBackTransaction(
            session ->
                uni(
                    queryFactory
                        .select(cat.name)
                        .from(cat)
                        .where(ours)
                        .orderBy(cat.id.asc())
                        .fetch()
                        .collectList()));
    assertThat(names).containsExactly("Bob", "Ruth", "Felix", "Allen");
  }

  @Test
  void fetchOne_and_fetchCount_emit_mono() {
    var ruth =
        inRolledBackTransaction(
            session -> uni(queryFactory.selectFrom(cat).where(cat.name.eq("Ruth")).fetchOne()));
    var count =
        inRolledBackTransaction(session -> uni(queryFactory.from(cat).where(ours).fetchCount()));
    assertThat(ruth.getId()).isEqualTo(1002);
    assertThat(count).isEqualTo(4L);
  }

  @Test
  void uni_primitives() {
    var names =
        inRolledBackTransaction(
            session ->
                queryFactory
                    .select(cat.name)
                    .from(cat)
                    .where(ours)
                    .orderBy(cat.name.asc())
                    .limit(2)
                    .offset(1)
                    .list());
    var first =
        inRolledBackTransaction(
            session ->
                queryFactory.select(cat.name).from(cat).where(ours).orderBy(cat.id.desc()).first());
    var none =
        inRolledBackTransaction(
            session -> queryFactory.selectFrom(cat).where(cat.name.eq("Nobody")).one());
    var count =
        inRolledBackTransaction(
            session -> queryFactory.from(cat).where(cat.bodyWeight.eq(2.0)).count());
    assertThat(names).containsExactly("Bob", "Felix");
    assertThat(first).isEqualTo("Allen");
    assertThat(none).isNull();
    assertThat(count).isEqualTo(2L);
  }

  @Test
  void one_fails_for_multiple_rows() {
    assertThatThrownBy(
            () ->
                inRolledBackTransaction(session -> queryFactory.selectFrom(cat).where(ours).one()))
        .isInstanceOf(NonUniqueResultException.class);
  }

  @Test
  void queries_join_the_session_of_the_enclosing_transaction() {
    var sessionFactory = database.sessionFactory();
    try {
      sessionFactory
          .withTransaction(
              session -> session.persistAll(new Cat("Bob", 1001, 1.0), new Cat("Ruth", 1002, 2.0)))
          .await()
          .indefinitely();
      var names =
          sessionFactory
              .withTransaction(
                  session ->
                      queryFactory
                          .update(cat)
                          .set(cat.name, "Robert")
                          .where(cat.id.eq(1001))
                          .executeUpdate()
                          .chain(
                              () ->
                                  queryFactory
                                      .select(cat.name)
                                      .from(cat)
                                      .where(ours)
                                      .orderBy(cat.id.asc())
                                      .list()))
              .await()
              .indefinitely();
      assertThat(names).containsExactly("Robert", "Ruth");
    } finally {
      sessionFactory
          .withTransaction(session -> queryFactory.delete(cat).where(ours).executeUpdate())
          .await()
          .indefinitely();
    }
    var remaining = queryFactory.from(cat).where(ours).count().await().indefinitely();
    assertThat(remaining).isZero();
  }

  @Test
  void update_and_delete_emit_affected_rows() {
    var updated =
        inRolledBackTransaction(
            session ->
                uni(
                    queryFactory
                        .update(cat)
                        .set(cat.bodyWeight, 5.0)
                        .where(cat.name.in("Ruth", "Felix"))
                        .execute()));
    var deleted =
        inRolledBackTransaction(
            session -> uni(queryFactory.delete(cat).where(cat.name.eq("Allen")).execute()));
    assertThat(updated).isEqualTo(2L);
    assertThat(deleted).isEqualTo(1L);
  }

  @Test
  void constructor_projection() {
    var summaries =
        inRolledBackTransaction(
            session ->
                queryFactory
                    .select(Projections.constructor(CatSummary.class, cat.id, cat.name))
                    .from(cat)
                    .where(ours)
                    .orderBy(cat.id.asc())
                    .list());
    assertThat(summaries)
        .containsExactly(
            new CatSummary(1001, "Bob"),
            new CatSummary(1002, "Ruth"),
            new CatSummary(1003, "Felix"),
            new CatSummary(1004, "Allen"));
  }

  @Test
  void collection_parameter() {
    var ids =
        inRolledBackTransaction(
            session ->
                queryFactory
                    .select(cat.id)
                    .from(cat)
                    .where(cat.name.in(List.of("Bob", "Allen")))
                    .orderBy(cat.id.asc())
                    .list());
    assertThat(ids).containsExactly(1001, 1004);
  }

  @Test
  void array_parameter_is_bound_as_list() {
    var names = new Param<>(String[].class, "names");
    var ids =
        inRolledBackTransaction(
            session ->
                queryFactory
                    .select(cat.id)
                    .from(cat)
                    .where(Expressions.booleanOperation(Ops.IN, cat.name, names))
                    .set(names, new String[] {"Ruth", "Felix"})
                    .orderBy(cat.id.asc())
                    .list());
    assertThat(ids).containsExactly(1002, 1003);
  }

  @Test
  void count_with_group_by() {
    var weights =
        inRolledBackTransaction(
            session -> queryFactory.from(cat).where(ours).groupBy(cat.bodyWeight).count());
    var weightsAndNames =
        inRolledBackTransaction(
            session ->
                queryFactory.from(cat).where(ours).groupBy(cat.bodyWeight, cat.name).count());
    assertThat(weights).isEqualTo(3L);
    assertThat(weightsAndNames).isEqualTo(4L);
  }

  @Test
  void fetch_join_returns_each_root_once() {
    var kitten = new QCat("kitten");
    var cats =
        inRolledBackTransaction(
            session ->
                queryFactory
                    .selectFrom(cat)
                    .leftJoin(cat.kittens, kitten)
                    .fetchJoin()
                    .where(ours)
                    .orderBy(cat.id.asc())
                    .list());
    var count =
        inRolledBackTransaction(
            session ->
                queryFactory
                    .selectFrom(cat)
                    .leftJoin(cat.kittens, kitten)
                    .fetchJoin()
                    .distinct()
                    .where(ours)
                    .count());
    assertThat(cats).extracting(Cat::getId).containsExactly(1001, 1002, 1003, 1004);
    assertThat(cats.get(0).getKittens()).extracting(Cat::getName).containsExactly("Ruth", "Felix");
    assertThat(count).isEqualTo(4L);
  }

  @Test
  void unset_parameter_fails_the_result() {
    var name = new Param<>(String.class, "name");
    var query = queryFactory.selectFrom(cat).where(cat.name.eq(name));
    assertThatThrownBy(() -> query.list().await().indefinitely())
        .isInstanceOf(ParamNotSetException.class)
        .hasMessageContaining("name");
    StepVerifier.create(query.fetch()).expectError(ParamNotSetException.class).verify();
  }
}
