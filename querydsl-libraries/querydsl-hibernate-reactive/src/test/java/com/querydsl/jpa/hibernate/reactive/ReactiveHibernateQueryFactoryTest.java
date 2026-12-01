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
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.function.Supplier;
import org.hibernate.reactive.mutiny.Mutiny;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

@Tag("com.querydsl.core.testutil.PostgreSQL")
class ReactiveHibernateQueryFactoryTest {

  @RegisterExtension
  static final ReactiveDatabaseExtension database = new ReactiveDatabaseExtension();

  private static final QCat cat = QCat.cat;

  private static final BooleanExpression seededCats = cat.id.between(1001, 1004);

  private ReactiveHibernateQueryFactory queryFactory;

  public record CatIdAndName(Integer id, String name) {}

  @BeforeEach
  void setUp() {
    queryFactory = new ReactiveHibernateQueryFactory(database.getSessionFactory());
  }

  private static List<Cat> createCatsWithKittens() {
    var bob = new Cat("Bob", 1001, 1.0);
    var ruth = new Cat("Ruth", 1002, 2.0);
    var felix = new Cat("Felix", 1003, 2.0);
    var allen = new Cat("Allen", 1004, 3.0);
    bob.addKitten(ruth);
    bob.addKitten(felix);
    return List.of(ruth, felix, allen, bob);
  }

  private <T> T awaitWithSeededCatsInRolledBackTransaction(
      Function<Mutiny.Session, Uni<T>> queryUnderTest) {
    return database
        .getSessionFactory()
        .withTransaction(
            (session, transaction) -> {
              transaction.markForRollback();
              return session
                  .persistAll(createCatsWithKittens().toArray())
                  .call(session::flush)
                  .chain(() -> queryUnderTest.apply(session));
            })
        .await()
        .indefinitely();
  }

  private static <T> Uni<T> toUni(Mono<T> mono) {
    return Uni.createFrom().completionStage(mono::toFuture);
  }

  private static <T> Uni<T> toUniOnBoundedElastic(Mono<T> mono) {
    return toUni(mono.subscribeOn(Schedulers.boundedElastic()));
  }

  @Test
  void fetch_emits_rows_as_flux() {
    var names =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                toUni(
                    queryFactory
                        .select(cat.name)
                        .from(cat)
                        .where(seededCats)
                        .orderBy(cat.id.asc())
                        .fetch()
                        .collectList()));
    assertThat(names).containsExactly("Bob", "Ruth", "Felix", "Allen");
  }

  @Test
  void fetchOne_emits_matching_entity_and_fetchCount_emits_matching_row_count() {
    var ruth =
        awaitWithSeededCatsInRolledBackTransaction(
            session -> toUni(queryFactory.selectFrom(cat).where(cat.name.eq("Ruth")).fetchOne()));
    var count =
        awaitWithSeededCatsInRolledBackTransaction(
            session -> toUni(queryFactory.from(cat).where(seededCats).fetchCount()));
    assertThat(ruth.getId()).isEqualTo(1002);
    assertThat(count).isEqualTo(4L);
  }

  @Test
  void uni_list_first_one_and_count_emit_values_or_null_when_absent() {
    var names =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                queryFactory
                    .select(cat.name)
                    .from(cat)
                    .where(seededCats)
                    .orderBy(cat.name.asc())
                    .limit(2)
                    .offset(1)
                    .list());
    var first =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                queryFactory
                    .select(cat.name)
                    .from(cat)
                    .where(seededCats)
                    .orderBy(cat.id.desc())
                    .first());
    var none =
        awaitWithSeededCatsInRolledBackTransaction(
            session -> queryFactory.selectFrom(cat).where(cat.name.eq("Nobody")).one());
    var count =
        awaitWithSeededCatsInRolledBackTransaction(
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
                awaitWithSeededCatsInRolledBackTransaction(
                    session -> queryFactory.selectFrom(cat).where(seededCats).one()))
        .isInstanceOf(NonUniqueResultException.class);
  }

  private String renameBobInClearedSession(boolean readOnlyBeforeList) {
    return awaitWithSeededCatsInRolledBackTransaction(
        session -> {
          session.clear();
          var query = queryFactory.selectFrom(cat).where(cat.id.eq(1001));
          if (readOnlyBeforeList) {
            query.setReadOnly(true);
          }
          var bobs = query.list();
          query.setReadOnly(true);
          return bobs.invoke(cats -> cats.get(0).setName("Robert"))
              .call(session::flush)
              .chain(() -> queryFactory.select(cat.name).from(cat).where(cat.id.eq(1001)).one());
        });
  }

  @Test
  void options_are_captured_when_the_uni_is_created() {
    assertThat(renameBobInClearedSession(true)).isEqualTo("Bob");
    assertThat(renameBobInClearedSession(false)).isEqualTo("Robert");
  }

  @Test
  void queries_join_the_session_of_the_enclosing_transaction() {
    var sessionFactory = database.getSessionFactory();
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
                          .executeAsUni()
                          .chain(
                              () ->
                                  queryFactory
                                      .select(cat.name)
                                      .from(cat)
                                      .where(seededCats)
                                      .orderBy(cat.id.asc())
                                      .list()))
              .await()
              .indefinitely();
      assertThat(names).containsExactly("Robert", "Ruth");
    } finally {
      sessionFactory
          .withTransaction(session -> queryFactory.delete(cat).where(seededCats).executeAsUni())
          .await()
          .indefinitely();
    }
    var remaining = queryFactory.from(cat).where(seededCats).count().await().indefinitely();
    assertThat(remaining).isZero();
  }

  private void awaitInRolledBackTransaction(Supplier<Uni<Long>> updateSupplier) {
    database
        .getSessionFactory()
        .withTransaction(
            (session, transaction) -> {
              transaction.markForRollback();
              return updateSupplier.get();
            })
        .await()
        .indefinitely();
  }

  private String nameOfCommittedBobAfter(Runnable rolledBackTransaction) {
    return withCommittedBob(
        () -> {
          rolledBackTransaction.run();
          return database
              .getSessionFactory()
              .withSession(
                  session -> queryFactory.select(cat.name).from(cat).where(cat.id.eq(1001)).one())
              .await()
              .indefinitely();
        });
  }

  private <T> T withCommittedBob(Supplier<T> action) {
    var sessionFactory = database.getSessionFactory();
    try {
      sessionFactory
          .withTransaction(session -> session.persist(new Cat("Bob", 1001, 1.0)))
          .await()
          .indefinitely();
      return action.get();
    } finally {
      sessionFactory
          .withTransaction(session -> queryFactory.delete(cat).where(seededCats).executeAsUni())
          .await()
          .indefinitely();
    }
  }

  @Test
  void update_built_outside_a_session_is_rolled_back_with_the_enclosing_transaction() {
    var update =
        queryFactory.update(cat).set(cat.name, "Robert").where(cat.id.eq(1001)).executeAsUni();
    assertThat(nameOfCommittedBobAfter(() -> awaitInRolledBackTransaction(() -> update)))
        .isEqualTo("Bob");
  }

  @Test
  void reactor_update_on_bounded_elastic_rolls_back_with_transaction() {
    var name =
        nameOfCommittedBobAfter(
            () ->
                awaitInRolledBackTransaction(
                    () ->
                        toUniOnBoundedElastic(
                            queryFactory
                                .update(cat)
                                .set(cat.name, "Robert")
                                .where(cat.id.eq(1001))
                                .execute())));
    assertThat(name).isEqualTo("Bob");
  }

  @Test
  void reactor_update_built_on_another_vertx_context_joins_the_subscribing_transaction() {
    var builtOnOtherContext = new CompletableFuture<Mono<Long>>();
    database
        .getVertx()
        .getOrCreateContext()
        .runOnContext(
            ignored ->
                builtOnOtherContext.complete(
                    queryFactory
                        .update(cat)
                        .set(cat.name, "Robert")
                        .where(cat.id.eq(1001))
                        .execute()));
    var update = builtOnOtherContext.join();
    var name = nameOfCommittedBobAfter(() -> awaitInRolledBackTransaction(() -> toUni(update)));
    assertThat(name).isEqualTo("Bob");
  }

  @Test
  void reactor_fetch_subscribed_on_bounded_elastic_sees_uncommitted_writes_of_the_transaction() {
    var names =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                toUniOnBoundedElastic(
                    queryFactory
                        .select(cat.name)
                        .from(cat)
                        .where(seededCats)
                        .orderBy(cat.id.asc())
                        .fetch()
                        .collectList()));
    assertThat(names).containsExactly("Bob", "Ruth", "Felix", "Allen");
  }

  @Test
  void reactor_failure_on_bounded_elastic_is_propagated_from_the_vertx_context() {
    var unsetNameParam = new Param<>(String.class, "name");
    assertThatThrownBy(
            () ->
                awaitWithSeededCatsInRolledBackTransaction(
                    session ->
                        toUniOnBoundedElastic(
                            queryFactory
                                .selectFrom(cat)
                                .where(cat.name.eq(unsetNameParam))
                                .fetch()
                                .then())))
        .isInstanceOf(ParamNotSetException.class);
  }

  @Test
  void reactor_mono_built_and_blocked_without_vertx_context_opens_its_own_session() {
    var blockedCatName =
        withCommittedBob(
            () ->
                queryFactory.select(cat.name).from(cat).where(cat.id.eq(1001)).fetchOne().block());
    assertThat(blockedCatName).isEqualTo("Bob");
  }

  @Test
  void update_and_delete_emit_affected_row_count() {
    var updated =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                toUni(
                    queryFactory
                        .update(cat)
                        .set(cat.bodyWeight, 5.0)
                        .where(cat.name.in("Ruth", "Felix"))
                        .execute()));
    var deleted =
        awaitWithSeededCatsInRolledBackTransaction(
            session -> toUni(queryFactory.delete(cat).where(cat.name.eq("Allen")).execute()));
    assertThat(updated).isEqualTo(2L);
    assertThat(deleted).isEqualTo(1L);
  }

  @Test
  void constructor_projection_builds_one_object_per_row_in_order() {
    var summaries =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                queryFactory
                    .select(Projections.constructor(CatIdAndName.class, cat.id, cat.name))
                    .from(cat)
                    .where(seededCats)
                    .orderBy(cat.id.asc())
                    .list());
    assertThat(summaries)
        .containsExactly(
            new CatIdAndName(1001, "Bob"),
            new CatIdAndName(1002, "Ruth"),
            new CatIdAndName(1003, "Felix"),
            new CatIdAndName(1004, "Allen"));
  }

  @Test
  void in_clause_with_collection_returns_matching_rows() {
    var ids =
        awaitWithSeededCatsInRolledBackTransaction(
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
        awaitWithSeededCatsInRolledBackTransaction(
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
  void count_returns_number_of_groups_when_grouped() {
    var groupCountByWeight =
        awaitWithSeededCatsInRolledBackTransaction(
            session -> queryFactory.from(cat).where(seededCats).groupBy(cat.bodyWeight).count());
    var groupCountByWeightAndName =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                queryFactory.from(cat).where(seededCats).groupBy(cat.bodyWeight, cat.name).count());
    assertThat(groupCountByWeight).isEqualTo(3L);
    assertThat(groupCountByWeightAndName).isEqualTo(4L);
  }

  @Test
  void fetch_join_returns_each_root_once() {
    var kitten = new QCat("kitten");
    var cats =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                queryFactory
                    .selectFrom(cat)
                    .leftJoin(cat.kittens, kitten)
                    .fetchJoin()
                    .where(seededCats)
                    .orderBy(cat.id.asc())
                    .list());
    var count =
        awaitWithSeededCatsInRolledBackTransaction(
            session ->
                queryFactory
                    .selectFrom(cat)
                    .leftJoin(cat.kittens, kitten)
                    .fetchJoin()
                    .distinct()
                    .where(seededCats)
                    .count());
    assertThat(cats).extracting(Cat::getId).containsExactly(1001, 1002, 1003, 1004);
    assertThat(cats.get(0).getKittens()).extracting(Cat::getName).containsExactly("Ruth", "Felix");
    assertThat(count).isEqualTo(4L);
  }

  @Test
  void unset_parameter_fails_uni_and_flux_with_ParamNotSetException() {
    var unsetNameParam = new Param<>(String.class, "name");
    var catsByUnsetName = queryFactory.selectFrom(cat).where(cat.name.eq(unsetNameParam));
    assertThatThrownBy(() -> catsByUnsetName.list().await().indefinitely())
        .isInstanceOf(ParamNotSetException.class)
        .hasMessageContaining("name");
    StepVerifier.create(catsByUnsetName.fetch()).expectError(ParamNotSetException.class).verify();
  }
}
