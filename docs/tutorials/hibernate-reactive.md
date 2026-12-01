---
layout: default
title: Querying Hibernate Reactive
parent: Tutorials
nav_order: 6
---

# Querying Hibernate Reactive

The `fluentq-hibernate-reactive` module runs fluentQ queries on
[Hibernate Reactive](https://hibernate.org/reactive/). Queries are built with the
same query types and the same HQL serialization as the
[JPA module]({{ site.baseurl }}/tutorials/jpa), and return Mutiny `Uni` or
Project Reactor `Mono`/`Flux` instead of blocking results.

## Maven Integration

Add the module next to Hibernate Reactive and a Vert.x SQL client for your
database:

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>fluentq-hibernate-reactive</artifactId>
  <version>{{ site.fluentq_version }}</version>
</dependency>
<dependency>
  <groupId>org.hibernate.reactive</groupId>
  <artifactId>hibernate-reactive-core</artifactId>
  <version>5.0.0.Final</version>
</dependency>
<dependency>
  <groupId>io.vertx</groupId>
  <artifactId>vertx-pg-client</artifactId>
</dependency>
```

Hibernate Reactive is a `provided` dependency of the module, so the version you
declare (or the one your framework, such as Quarkus, manages) is used. Hibernate
Reactive 5 runs on Hibernate ORM 8, the same version as `fluentq-jpa`.

Generate the query types with the `jpa` classifier of `fluentq-apt`, as
described in the [JPA tutorial]({{ site.baseurl }}/tutorials/jpa#maven-integration).

## Creating Queries

`ReactiveHibernateQueryFactory` creates queries, updates and deletes. It is built from a `Mutiny.SessionFactory`. It runs each statement in the session of the enclosing `withSession` or `withTransaction`. If there is no session, it opens a new one:

```java
Mutiny.SessionFactory sessionFactory = ...;
ReactiveHibernateQueryFactory queryFactory = new ReactiveHibernateQueryFactory(sessionFactory);

QCustomer customer = QCustomer.customer;

Uni<List<Customer>> bobs =
    sessionFactory.withTransaction(
        session -> queryFactory.selectFrom(customer).where(customer.firstName.eq("Bob")).list());
```

The module never opens transactions itself. To use one session explicitly, pass
it through `ReactiveSessionProvider.ofSession(session)`; a `Supplier<Mutiny.Session>`
is accepted through `ofSessionSupplier` as well.

The enclosing session is found through the Vert.x context. A `Mono` or `Flux` joins the transaction of the Vert.x context it is subscribed on. Reactor methods also remember the Vert.x context they are called on. If you subscribe off the event loop, for example with `subscribeOn(Schedulers.boundedElastic())`, the statement switches back to that remembered context. So a `Mono` built inside `withTransaction` still runs inside the enclosing transaction. However, a `Mono` built off the event loop does not have a context to remember. If you also subscribe to it off the event loop, it starts its own session, just like a `Uni` does.

Hibernate Reactive sessions are not thread-safe and must not run two statements
at the same time. Chain the statements of one session, never zip them:

```java
sessionFactory.withTransaction(
    session ->
        queryFactory
            .update(customer)
            .set(customer.firstName, "Robert")
            .where(customer.firstName.eq("Bob"))
            .executeAsUni()
            .chain(() -> queryFactory.selectFrom(customer).list()));
```

A runnable Vert.x web application is in
[`querydsl-example-hibernate-reactive`](https://github.com/OpenFeign/querydsl/tree/8.x/querydsl-examples/querydsl-example-hibernate-reactive).

## Results

The query exposes Mutiny methods. It also exposes the Reactor methods of `ReactiveFetchableQuery`, which work on top of them:

| Mutiny | Reactor | Result |
|:-------|:--------|:-------|
| `list()` | `fetch()` | all rows |
| `one()` | `fetchOne()` | the only row, or empty; fails with `NonUniqueResultException` for more |
| `first()` | `fetchFirst()` | the first row, or empty |
| `count()` | `fetchCount()` | the number of rows |

`first()` fetches a single row. `fetchFirst()` takes the first row of `fetch()`. So prefer `first()`, or set `limit(1)`, for large results. Updates and deletes return the number of affected rows. `executeAsUni()` returns `Uni<Long>` and `execute()` returns `Mono<Long>`. Users of the `Stage` API can convert a `Uni` with `subscribeAsCompletionStage()`.

Projections such as `Projections.constructor(...)` and tuples are mapped
client-side, and fetch joins return each root entity once. Collection and array
parameters are bound as lists.

Query options such as `setCacheable`, `setCacheRegion`, `setComment`,
`setReadOnly`, `setFlushMode` and `setLockMode` are applied to the
Hibernate Reactive query. All of them except `setLockMode` come from
`HibernateOptionsQuery`, which `HibernateQuery` implements as well. `setLockMode`
takes a lock mode per alias, while `HibernateQuery` on Hibernate ORM 8 applies one
lock mode per query.

## Unsupported Features

The following are not supported yet:

- insert clauses
- scrolling, iterating and streaming results; `fetch()` loads the full result
- fetch size and query timeout
- native SQL queries
- common table expressions (`with`)
- lock modes on updates and deletes
