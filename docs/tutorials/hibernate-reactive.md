---
layout: default
title: Querying Hibernate Reactive
parent: Tutorials
nav_order: 6
---

# Querying Hibernate Reactive

The `querydsl-hibernate-reactive` module runs Querydsl queries on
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
  <artifactId>querydsl-hibernate-reactive</artifactId>
  <version>{{ site.querydsl_version }}</version>
</dependency>
<dependency>
  <groupId>org.hibernate.reactive</groupId>
  <artifactId>hibernate-reactive-core</artifactId>
  <version>4.5.15.Final</version>
</dependency>
<dependency>
  <groupId>io.vertx</groupId>
  <artifactId>vertx-pg-client</artifactId>
</dependency>
```

Hibernate Reactive is a `provided` dependency of the module, so the version you
declare (or the one your framework, such as Quarkus, manages) is used.

Generate the query types with the `jpa` classifier of `querydsl-apt`, as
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

The enclosing session is found through the Vert.x context. The Reactor methods
remember the Vert.x context they are called on, so a `Mono` or `Flux` built inside
`withTransaction` and subscribed on another thread, for example after
`subscribeOn(Schedulers.boundedElastic())`, switches back to that context and runs in
the enclosing transaction. A `Mono` built off the event loop has no context to
remember; it opens a session of its own when subscribed, as a `Uni` does.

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
[`querydsl-example-hibernate-reactive`](https://github.com/OpenFeign/querydsl/tree/master/querydsl-examples/querydsl-example-hibernate-reactive).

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
Hibernate Reactive query.

## Unsupported Features

The following are not supported yet:

- insert clauses
- scrolling, iterating and streaming results; `fetch()` loads the full result
- fetch size and query timeout
- native SQL queries
- common table expressions (`with`)
- lock modes on updates and deletes
