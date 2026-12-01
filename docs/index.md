---
layout: default
title: Home
nav_order: 1
---

# <img src="{{ site.baseurl }}/assets/images/logo.png" alt="fluentQ logo" width="80" style="vertical-align: middle; margin-right: 15px;"> fluentQ Reference Documentation
{: .fs-9 }

Type-safe SQL-like queries for Java.
{: .fs-6 .fw-300 }

[Get Started with JPA]({{ site.baseurl }}/tutorials/jpa){: .btn .btn-primary .fs-5 .mb-4 .mb-md-0 .mr-2 }
[View on GitHub](https://github.com/OpenFeign/fluentq){: .btn .fs-5 .mb-4 .mb-md-0 }

---

fluentQ is a framework that enables the construction of statically typed
SQL-like queries for multiple backends in Java. Instead of writing queries as
inline strings or externalizing them into XML files, you construct them via a
fluent API.

## Benefits

- **Code completion in your IDE** — discover available columns and operations as
  you type.
- **Syntactically valid queries** — the compiler catches most query mistakes
  before runtime.
- **Safe domain references** — properties are referenced through generated
  types, not strings.
- **Refactoring friendly** — rename a field and every query that uses it updates
  automatically.

## Supported Backends

| Module | Artifact |
|:-------|:---------|
| [JPA (Hibernate / EclipseLink)]({{ site.baseurl }}/tutorials/jpa) | `{{ site.group_id }}:fluentq-jpa` |
| [SQL (JDBC)]({{ site.baseurl }}/tutorials/sql) | `{{ site.group_id }}:fluentq-sql` |
| [R2DBC (Reactive SQL)]({{ site.baseurl }}/tutorials/r2dbc) | `{{ site.group_id }}:fluentq-r2dbc` |
| [Hibernate Reactive]({{ site.baseurl }}/tutorials/hibernate-reactive) | `{{ site.group_id }}:fluentq-hibernate-reactive` |
| [MongoDB]({{ site.baseurl }}/tutorials/mongodb) | `{{ site.group_id }}:fluentq-mongodb` |
| [Lucene]({{ site.baseurl }}/tutorials/lucene) | `{{ site.group_id }}:fluentq-lucene` |
| [Cassandra]({{ site.baseurl }}/tutorials/cassandra) | `{{ site.group_id }}:fluentq-cassandra` |
| [Collections]({{ site.baseurl }}/tutorials/collections) | `{{ site.group_id }}:fluentq-collections` |
| [Spatial]({{ site.baseurl }}/tutorials/spatial) | `{{ site.group_id }}:fluentq-sql-spatial` |
| [Vector]({{ site.baseurl }}/tutorials/vector) | `{{ site.group_id }}:fluentq-sql-vector`, `{{ site.group_id }}:fluentq-vector` |
| [JSON]({{ site.baseurl }}/tutorials/json) | `{{ site.group_id }}:fluentq-sql-json` |
| [Full-Text Search]({{ site.baseurl }}/tutorials/fulltext) | `{{ site.group_id }}:fluentq-sql-fulltext` |
| [Kotlin Extensions]({{ site.baseurl }}/tutorials/kotlin) | `{{ site.group_id }}:fluentq-kotlin` |
| [Scala Extensions]({{ site.baseurl }}/tutorials/scala) | `{{ site.group_id }}:fluentq-scala` |

## Quick Example

```java
QCustomer customer = QCustomer.customer;
List<Customer> bobs = queryFactory.selectFrom(customer)
    .where(customer.firstName.eq("Bob"))
    .orderBy(customer.lastName.asc())
    .fetch();
```

## Current Version

The latest release is **{{ site.fluentq_version }}**. Add it to your Maven
project:

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>fluentq-jpa</artifactId>
  <version>{{ site.fluentq_version }}</version>
</dependency>
```

See the [Migration Guide]({{ site.baseurl }}/migration-8) if you are upgrading
from the original Querydsl packages.
