## FluentQ Hibernate Reactive

Runs FluentQ JPA queries on [Hibernate Reactive](https://hibernate.org/reactive/), returning Mutiny `Uni` or Reactor `Mono`/`Flux`.

```XML
<dependency>
  <groupId>io.github.openfeign.fluentq</groupId>
  <artifactId>fluentq-hibernate-reactive</artifactId>
  <version>${fluentq.version}</version>
</dependency>
```

```java
ReactiveHibernateQueryFactory queryFactory = new ReactiveHibernateQueryFactory(sessionFactory);

Uni<List<Customer>> bobs =
    sessionFactory.withTransaction(
        session -> queryFactory.selectFrom(customer).where(customer.firstName.eq("Bob")).list());
```

See the [tutorial](https://openfeign.github.io/fluentq/tutorials/hibernate-reactive) for sessions, results and the features that are not supported yet.
