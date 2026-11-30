---
layout: default
title: Schema as Code
parent: Guides
nav_order: 5
---

# Schema as Code

`querydsl-sql-schema` lets you declare SQL tables in Java. A declaration is a regular
Querydsl SQL query type, so you can query it without any code generation step. It is also
the source of the table's DDL. You can render that DDL yourself, write it from Maven, or hand
it to [Atlas](https://atlasgo.io) to diff, lint and generate migrations.

```xml
<dependency>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-sql-schema</artifactId>
  <version>{{ site.querydsl_version }}</version>
</dependency>
```

## Declaring tables

Extend `com.querydsl.sql.schema.Table`. Each column factory creates the query path and
records the column's DDL. The optional lambda configures the column. Columns are nullable
unless you call `notNull()`.

```java
public class QCustomer extends Table<CustomerRow> {

  public static final QCustomer customer = new QCustomer("c");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());
  public final StringPath name = varchar("name", 100, c -> c.notNull());
  public final StringPath email = varchar("email", 200, c -> c.unique());
  public final PrimaryKey<CustomerRow> pk = primaryKey("pk_customer", id);

  public QCustomer(String variable) {
    super(CustomerRow.class, variable, "public", "customer");
  }
}

public class QOrder extends Table<OrderRow> {

  public static final QOrder order = new QOrder("o");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());
  public final NumberPath<Long> customerId =
      bigint("customer_id", c -> c.notNull().propertyName("customerId"));
  public final StringPath status = varchar("status", 20, c -> c.notNull().defaultValue("NEW"));
  public final NumberPath<BigDecimal> total = decimal("total", 12, 2, c -> c.notNull());
  public final DateTimePath<LocalDateTime> createdAt =
      timestamp("created_at", c -> c.notNull().propertyName("createdAt")
          .defaultExpression(DateTimeExpression.currentTimestamp()));

  public final PrimaryKey<OrderRow> pk = primaryKey("pk_orders", id);
  public final ForeignKey<CustomerRow> customerFk =
      foreignKey("fk_orders_customer", customerId, QCustomer.class, "id",
          fk -> fk.onDelete(ForeignKeyAction.CASCADE));

  public QOrder(String variable) {
    super(OrderRow.class, variable, "public", "orders");
    index("ix_orders_customer", customerId, createdAt);
    index("ux_orders_open", List.of(customerId), ix -> ix.unique().where(status.eq("NEW")));
    check("ck_orders_total", total.goe(BigDecimal.ZERO));
  }
}
```

- **Column factories:** `smallint`, `integer`, `bigint`, `decimal`, `real`, `doublePrecision`,
  `bool`, `character`, `varchar`, `text`, `date`, `time`, `timestamp`, `timestampWithTimeZone`,
  `uuid`, `bytes`, and `column(name, ColumnType)` for any other type.
- **Column options:** `notNull()`, `identity()`, `unique()`, `defaultValue(literal)`,
  `defaultExpression(expression)`, `defaultSql("raw sql")`, and `propertyName("name")`, which
  sets the path name when it differs from the column name. `overrideTypeName(DdlDialect.X,
  "type")` overrides the column type for one dialect.
- **Constraints and indexes:** `primaryKey`, `foreignKey`, `index`, `uniqueIndex`, `check` and
  `checkSql`. Declare indexes and checks in the constructor, where the column fields are already
  set. Primary key columns are not null. `index(name, columns, ix -> ...)` takes index options:
  `unique()`, `where(predicate)` for a partial index, and `using(method)` for an index kind.
- **Foreign keys:** a foreign key names its target as a table class plus *property* names on
  that class. The target needs a public static instance or a public `(String)` constructor. A
  missing target or an unknown property fails when the schema is read.

Checks, partial index conditions and default expressions are Querydsl expressions, rendered
with inline literals.

`Table` shares its simple name with `jakarta.persistence.Table`. A file that needs both must
fully qualify one of them.

## Querying

The declaration is the query type. The row type parameter drives `selectFrom(table).fetch()`.
A record whose components follow the column declaration order works:

```java
public record OrderRow(
    Long id, Long customerId, String status, BigDecimal total, LocalDateTime createdAt) {}

List<OrderRow> rows = queryFactory.selectFrom(order).fetch();

List<String> names = queryFactory.select(customer.name)
    .from(order)
    .join(customer).on(order.customerFk.on(customer))
    .fetch();
```

Use `Table<Tuple>` when you don't need a row type.

## Rendering DDL

```java
List<String> statements = DdlGenerator.of(DdlDialect.POSTGRESQL).createStatements(customer, order);
List<String> drops = DdlGenerator.of(DdlDialect.POSTGRESQL).dropStatements(customer, order);
```

`DdlGenerator` emits the statements in this order:

1. `create table` statements, including primary keys and checks.
2. `create index` statements.
3. Foreign keys, as `alter table ... add constraint`. This makes table order and reference
   cycles irrelevant.

Identifier quoting, schema printing and table or column overrides follow the
`Configuration`. Pass one with `DdlGenerator.of(dialect, configuration)` so that the DDL names
the same objects your queries do. By default the dialect's standard templates are used, and
they don't print schema names.

The dialect is always explicit, as one of the `DdlDialect` constants (`DdlDialect.values()`
lists them all). If a declaration uses something the dialect can't express, rendering throws
`UnsupportedDdlException` instead of emitting something different. Examples on MySQL and
MariaDB:

- `timestamp with time zone`
- partial indexes
- `on delete set default`
- tsvector columns

Some dialects render differently to fit the database:

- **SQLite and Turso:** foreign keys are part of `create table`, and the tables are ordered
  by their dependencies. An identity column becomes `integer primary key autoincrement`.
- **DuckDB:** foreign keys are part of `create table`, and only `no action` and `restrict`
  are allowed. Identity columns default to `nextval` of a sequence created with the table.
- **Derby:** `on update` accepts only `no action` and `restrict`.

Classic Q-classes (generated by `querydsl:export` or written by hand) can be rendered too, but
only lossily. They carry column types, nullability and the primary key, so their DDL lacks
defaults, indexes and foreign keys.

## Vendor types

The optional modules provide column types and index kinds for `Table` declarations:

| Module | Column types | Index kind |
|---|---|---|
| `querydsl-sql-json` | `JsonColumnTypes.json()`, `jsonb()` | |
| `querydsl-sql-vector` | `VectorColumnTypes.vector(dimensions)` | `VectorIndexMethod.COSINE`, `EUCLIDEAN`, `INNER_PRODUCT` |
| `querydsl-sql-spatial` | `SpatialColumnTypes.point(srid)`, `lineString`, `polygon`, `geometry` | `SpatialIndexMethod.SPATIAL` |
| `querydsl-sql-fulltext` | `FullTextColumnTypes.tsvector()`, `varchar(n)`, `text()` | `FullTextIndexMethod.FULL_TEXT` |

```java
public final VectorPath embedding =
    column("embedding", VectorColumnTypes.vector(1536), c -> c.notNull());
public final PointPath<Point> location =
    column("location", SpatialColumnTypes.point(4326), c -> c.notNull());

public QDocument(String variable) {
  super(Tuple.class, variable, null, "document");
  index("ix_document_embedding", List.of(embedding), ix -> ix.using(VectorIndexMethod.COSINE));
  index("ix_document_location", List.of(location), ix -> ix.using(SpatialIndexMethod.SPATIAL));
}
```

## Maven

The `schema-ddl` goal renders tables from the compiled project:

```xml
<plugin>
  <groupId>{{ site.group_id }}</groupId>
  <artifactId>querydsl-maven-plugin</artifactId>
  <version>{{ site.querydsl_version }}</version>
  <configuration>
    <dialect>POSTGRESQL</dialect>
    <packages>
      <package>com.example.db</package>
    </packages>
    <outputFile>${project.build.directory}/schema.sql</outputFile>
  </configuration>
</plugin>
```

`packages` are scanned for concrete `Table` subclasses. `classes` lists tables explicitly,
including classic Q-classes and classes from dependencies. Without `outputFile`, the script
goes to standard output. `delimiter` (default `;`) terminates each statement.

## Pulling declarations from a database

`querydsl:export` with `schemaDsl` set to `true` generates `Table` declarations instead of
classic Q-classes. Use it to adopt schema as code on an existing database.

```xml
<configuration>
  <jdbcDriver>org.postgresql.Driver</jdbcDriver>
  <jdbcUrl>jdbc:postgresql://localhost:5432/app</jdbcUrl>
  <packageName>com.example.db</packageName>
  <targetFolder>${project.basedir}/src/main/java</targetFolder>
  <schemaDsl>true</schemaDsl>
</configuration>
```

What gets generated:

- **Columns.** Types, nullability, identity columns and defaults, the last as `defaultSql`
  with the database's own spelling. When a property name differs from its column name, the
  column gets `property(...)`.
- **Keys and indexes.** The primary key, foreign keys with their delete and update rules,
  and plain and unique indexes.
- **Vendor types.** With `querydsl-sql-json`, `-vector`, `-spatial` or `-fulltext` on the
  plugin classpath, jsonb, vector (including its dimension), geometry and tsvector columns map
  to the module's column types.
- **Unmapped types.** Any other vendor type becomes `ColumnTypes.vendor("type", Object.class)`.

Check constraints come from the standard `information_schema` views as `checkSql` on
PostgreSQL, MySQL, MariaDB, H2 and HSQLDB.

JDBC metadata cannot report some things, so the generated declarations leave them out:

- check constraints on the other databases
- unique constraints on Derby
- partial index conditions
- index methods such as GIN, HNSW, `fulltext` or `spatial`
- geometry SRIDs and subtypes

Add these to the declaration by hand. The generated code is Java only. Type, numeric and
rename mappings of the classic export don't apply.

## Atlas

Atlas [external schemas](https://atlasgo.io/atlas-schema/external) run a program that prints
DDL. The `schema-ddl` goal is that program:

```hcl
data "external_schema" "querydsl" {
  program = [
    "./mvnw", "-q", "process-classes", "querydsl:schema-ddl",
    "-Dquerydsl.dialect=POSTGRESQL",
  ]
}

env "querydsl" {
  src = data.external_schema.querydsl.url
  dev = "docker://postgres/16/dev?search_path=public"
  migration {
    dir = "file://migrations"
  }
}
```

With that in place:

- `atlas migrate diff --env querydsl` writes the next versioned migration.
- `atlas schema apply --env querydsl --url <database>` applies the declared state directly.
- Atlas also lints migrations and detects drift.
