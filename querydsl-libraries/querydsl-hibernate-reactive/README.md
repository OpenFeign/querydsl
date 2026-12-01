## Querydsl Hibernate Reactive

Runs Querydsl JPA queries on [Hibernate Reactive](https://hibernate.org/reactive/), returning Mutiny `Uni` or Reactor `Mono`/`Flux`.

```XML
<dependency>
  <groupId>io.github.openfeign.querydsl</groupId>
  <artifactId>querydsl-hibernate-reactive</artifactId>
  <version>${querydsl.version}</version>
</dependency>
```

```java
ReactiveHibernateQueryFactory queryFactory = new ReactiveHibernateQueryFactory(sessionFactory);

Uni<List<Customer>> bobs =
    sessionFactory.withTransaction(
        session -> queryFactory.selectFrom(customer).where(customer.firstName.eq("Bob")).list());
```

See the [tutorial](https://openfeign.github.io/querydsl/tutorials/hibernate-reactive) for sessions, results and the features that are not supported yet.
