---
layout: default
title: Schema as code (design analysis)
nav_exclude: true
---

# Schema as code for Querydsl SQL

Status: analysis, no code yet. Scope: `querydsl-sql` / `querydsl-r2dbc` users (JPA users already have
`hbm2ddl` and the JPA 3.2 `SchemaManager`, see [Prior art](#5-prior-art-on-the-jvm)).

Sources: [Atlas, "Why schema as code"](https://atlasgo.io/blog/2024/01/24/why-schema-as-code),
[Atlas external schema](https://atlasgo.io/atlas-schema/external),
[Drizzle overview](https://orm.drizzle.team/docs/overview),
[Drizzle schema declaration](https://orm.drizzle.team/docs/sql-schema-declaration),
[drizzle-kit](https://orm.drizzle.team/docs/kit-overview),
[Drizzle migrations](https://orm.drizzle.team/docs/migrations). Code surveyed on `master` (8febd7193)
and `origin/8.x` (0640410f7); the relevant code is identical on both lines apart from the
`com.querydsl` to `fluentq` rename.

## TL;DR

- Querydsl SQL already has the right shape: a hand-written `RelationalPathBase` subclass *is* a
  queryable schema declaration, exactly like a Drizzle `pgTable(...)` or an Exposed `Table`. What is
  missing is (1) enough metadata on it to render faithful DDL, and (2) any tooling that goes from that
  declaration to the database. Today the only arrow is database to code (`querydsl:export`).
- Build a dialect-neutral **schema model** with several readers (Q-classes, JDBC metadata, JSON
  snapshot) and several writers (DDL, ALTER diff, Atlas, Liquibase). Every option below is a
  reader/writer pair on that one model.
- **First slice (master, additive):** new module `querydsl-sql-schema` with the model, a Q-class
  reader, a DDL renderer for PostgreSQL/MySQL/H2, and a Maven goal that prints `;`-separated DDL. That
  output is exactly what Atlas' `external_schema` loader consumes, so users get Atlas diffing,
  linting, drift detection and versioned migrations on day one without us writing a diff engine.
- **Then:** a validate-only diff (`querydsl:schema-check`, the `hbm2ddl validate` equivalent) on
  master; migration generation only if demand shows up after Atlas/Liquibase interop.
- **8.x:** the declarative, codegen-free table DSL (Drizzle-style) and making schema metadata the
  default in generated code. Those are API design decisions that benefit from 8.x freedom.

## 1. What schema as code means here

The Atlas argument: the desired end state of the schema lives in code and is reviewed like code; a
tool computes the plan (diff) from that state to a target (live DB, previous snapshot), lints it, and
detects drift (out-of-band changes) on every run. Versioned migration files can still be the
deployment artefact, but they are generated from the diff instead of being the source of truth.

Drizzle applies that to an ORM: `pgTable("users", { id: integer().primaryKey(), ... })` is
simultaneously the query type and the schema; `drizzle-kit` turns it into DDL and migrations.

For Querydsl the source of truth would be a Java (or Kotlin) table declaration, from which we:

- (a) **render DDL** per dialect (`CREATE TABLE`, indexes, constraints);
- (b) **diff** it against a live database (JDBC metadata) or a stored snapshot and emit migration SQL
  per dialect, or just report drift;
- (c) **query it directly** with no APT/codegen step. For `querydsl-sql` this is already true for
  hand-written Q-classes; the gap is ergonomics and metadata richness, not the query side.

### Drizzle mapping

| Drizzle | Querydsl today | Gap |
|---|---|---|
| Schema files (`pgTable`, column builders, `.notNull()`, `.default()`, `.references()`, indexes in the 3rd arg) | Hand-written or generated `RelationalPathBase` subclass with `addMetadata(path, ColumnMetadata...)`, `createPrimaryKey`, `createForeignKey` | Metadata is lossy (section 2); declaring by hand is verbose (`createString` + separate `addMetadata` call per column) |
| Schema doubles as query type | Yes, Q-class is the query type | None |
| `drizzle-kit pull` (DB to TS schema) | `querydsl:export` / `MetaDataExporter` | Drops vendor type name, defaults, identity, indexes, FK actions, checks |
| `drizzle-kit export` (schema to SQL DDL, used to feed Atlas) | Nothing | Option A |
| `drizzle-kit generate` (diff vs previous `snapshot.json`, prompt for renames, write `migration.sql`) | Nothing | Option B |
| `drizzle-kit migrate` (apply files, track history) | Nothing; users run Flyway/Liquibase | Don't build; emit files those tools run |
| `drizzle-kit push` (diff and apply, no files) | Nothing | Option B, dev-only |
| `drizzle-kit check` / `up` (snapshot collisions/upgrades) | n/a | Only needed if we own snapshots |
| `relations()` + relational query API (`with: { posts: true }`) | `ForeignKey.on(target)` join predicates, inverse FKs | A relational fetch API is out of scope |
| `$inferSelect` row types | Bean generation in `export`, `Projections`, `Tuple` | Fine as is; a record projection could come with option C |
| `pgEnum`, `pgSchema` | Schema name on the Q-class; enums via `EnumByNameType` | No `CREATE TYPE` for enums |

### Atlas mapping

| Atlas | Querydsl equivalent |
|---|---|
| Declarative `schema apply` (desired state to DB) | `push` (option B, dev databases) |
| Versioned `migrate diff` (write next migration file) | `generate` (option B), or let Atlas do it from our DDL (option D) |
| Diffing through a dev database for normalization | We would need the same trick (spin up Testcontainers/H2) or accept false positives |
| Migration linting (destructive changes, table locks, backward incompatibility) | Nothing; delegate to Atlas |
| Drift detection | `schema-check` goal (validate Q-classes against a live DB) |
| External schema loader (program prints SQL DDL, Atlas parses it in a dev DB) | Option A output plugs in directly; Atlas lists Hibernate, Drizzle, GORM, Prisma, EF Core loaders, none for Querydsl or jOOQ |

## 2. What exists today

### Schema information carried by a Q-class

`RelationalPathBase` (identical on master and 8.x) holds:

| Fact | Where | Notes |
|---|---|---|
| Schema and table name | constructor, `SchemaAndTable` | OK |
| Column name, ordinal | `ColumnMetadata.named(..).withIndex(..)` | OK |
| JDBC type code | `ColumnMetadata.ofType(Types.X)` | Only the `java.sql.Types` int. Vendor `TYPE_NAME` is read by `MetaDataExporter.handleColumn` and then discarded, so `jsonb`, `uuid`, `vector(1536)`, `geometry(Point,4326)`, `tsvector`, `citext`, `text` vs `varchar` are all lost |
| Nullability | `ColumnMetadata.notNull()` | OK |
| Size, decimal digits | `withSize`, `withDigits` | OK |
| Default value | none | `COLUMN_DEF` is read only to decide whether to add `@NotNull` |
| Identity / auto increment, sequences | none | `IS_AUTOINCREMENT` not read |
| Primary key | `createPrimaryKey(cols...)` | No constraint name at runtime (only the field name) |
| Foreign keys | `createForeignKey(local, "FOREIGN_COL")` | **Referenced table is not stored**: `ForeignKey.entity` is the owning table, the target appears only as the generic type argument (often the bean class, e.g. `ForeignKey<Employee>`). No constraint name, no `ON DELETE/UPDATE` rules |
| Indexes, unique constraints | none | `querydsl-sql-codegen` has an unused `support/IndexData`; only `querydsl-sql-fulltext` reads index metadata (`FullTextMetadataReader`, `FullTextIndex`) and only for querying |
| Check constraints, comments (`REMARKS`), views vs tables, enum types, collations, partitions | none | |

Custom-type modules (`querydsl-sql-json`, `-spatial`, `-vector`, `-fulltext`) register
`Type<T>` implementations and codegen `Extension`s that map vendor type names to Java types and path
classes, but `Type.getSQLTypes()` only returns JDBC codes. Nothing maps back from a Java type to a
vendor DDL type name, which is exactly what DDL rendering needs for these modules.

Extension points worth reusing: `TableMetadataReader` (SPI in `SQLCodegenModule.TABLE_METADATA_READERS`,
called per table during export), codegen `Extension` via `ServiceLoader`, `SQLTemplates`'
`getTypeNameForCode` / `addTypeNameToCode` per dialect, `KeyDataFactory` (PK/FK JDBC reading).

### Existing DDL clause

`com.querydsl.sql.ddl` (`fluentq.sql.ddl` on 8.x, byte-for-byte the same after the rename) is
`CreateTableClause` + `DropTableClause` plus small data holders, ~520 lines total. It is only used by
test fixtures (`Connections` in `querydsl-sql` and `querydsl-r2dbc` tests); most fixtures use raw SQL
strings instead.

- Supports: columns by Java class (type name via `Configuration.getTypeName`), `size`, `notNull`,
  `autoIncrement`, named PK, named FK `references(table, cols)`, plain and unique indexes.
- Missing: schema-qualified names (only the table is quoted), defaults, checks, unique constraints,
  FK actions, comments, `IF [NOT] EXISTS`, `ALTER TABLE` of any kind, a way to get the SQL without
  executing it (it calls `Statement.execute` and logs to JUL/`System.err`), building from a
  `RelationalPath`.
- Dialect coverage is thin: `SQLTemplates` defaults are MySQL/H2 flavoured (`" auto_increment"`).
  Only Derby, DB2 (`generated always as identity`) and HSQLDB (`identity`) override `autoIncrement`;
  PostgreSQL, Oracle, SQL Server, SQLite, Firebird, Teradata would render invalid identity columns.
  Type names are overridden in PostgreSQL, DB2 and Firebird templates only.
- `querydsl-r2dbc` carries its own `SQLTemplates` copies, so dialect DDL work would have to be done
  twice unless the renderer depends only on `querydsl-sql` templates (r2dbc already depends on
  `querydsl-sql`).

Conclusion: the clause is a test utility, not a foundation. The new work should build its own renderer
on `SQLTemplates` type names and leave `CreateTableClause` alone on master (japicmp), possibly
deprecating it later.

## 3. Options

All options share one internal model, roughly:

```
Schema -> Table(schema, name, comment)
  Column(name, jdbcType, typeName, size, digits, nullable, default, identity, comment)
  PrimaryKey(name, columns)
  ForeignKey(name, columns, refTable, refColumns, onDelete, onUpdate)
  Index(name, columns, unique, predicate) / Unique(name, columns) / Check(name, expression)
```

Readers: `QClassSchemaReader` (reflection over `RelationalPath` instances found by classgraph, which
`querydsl-sql` already depends on), `JdbcSchemaReader` (extracted from `MetaDataExporter` /
`KeyDataFactory`), `SnapshotReader` (JSON). Writers: `DdlWriter` per dialect, `DiffWriter`
(ALTERs), `AtlasHclWriter`, `LiquibaseChangelogWriter`, and the existing Q-class serializer. This
is one deep module with a narrow interface (`read() -> Schema`, `write(Schema)`,
`diff(Schema, Schema) -> List<Change>`), not a family of clauses.

### Prerequisite: richer metadata (needed by A, B, D; subsumed by C)

Additive on master:

- `ColumnMetadata.withTypeName(String)`, `withDefault(String)`, `autoIncrement()`, `withComment(..)`.
  Adding methods to a `final` class is japicmp-compatible. Keep `equals`/`hashCode` semantics
  stable or document the change.
- `RelationalPathBase`: protected `createForeignKey(local, RelationalPath<?> target, foreign)` overload
  (or a target `SchemaAndTable`), and `addIndex(name, unique, paths...)` / `addCheck(..)`. Protected
  additions to a non-final public class are binary-compatible.
- `querydsl-sql-codegen`: opt-in flag (e.g. `exportSchemaMetadata`, default `false` so generated code
  is unchanged) that emits the extra metadata, reads indexes via `getIndexInfo`, FK rules, `COLUMN_DEF`,
  `IS_AUTOINCREMENT`, `TYPE_NAME`, `REMARKS`. Custom-type modules contribute their DDL type names
  through their existing codegen `Extension`.

Size: ~1-1.5k LOC plus codegen expectation updates. Risk: low.

### A. DDL generation from Q-classes plus Maven goal

`querydsl-sql-schema` module with model, Q-class reader, `DdlWriter`; Maven goal
`querydsl:schema-ddl` (scan packages or explicit classes, choose dialect via `SQLTemplates` class,
write to a file or stdout). Also a runtime API (`SchemaDdl.of(templates).create(QUser.user, ...)`)
for tests and Testcontainers bootstrapping.

- Pros: immediately useful (test fixtures, Flyway baseline `V1__init.sql`, docs), small, dialect work
  is incremental, and it is the Atlas loader contract (option D) for free.
- Cons: only as good as the metadata, so it depends on the prerequisite; generated DDL from a lossy
  export round trip will surprise people (types like `text` become `varchar`).
- Size: ~2-3k LOC including PostgreSQL, MySQL/MariaDB, H2 renderers and tests; each further dialect
  ~200-400 LOC mostly for identity, types and quoting.

### B. Diff engine (Q-classes vs JDBC metadata or snapshot)

Two very different sizes hide here:

- **B1 validate / drift detection** (`querydsl:schema-check`, runtime `SchemaValidator`): compare model
  vs live DB, report missing tables/columns, nullability, type and FK mismatches, fail the build.
  Equivalent to `hbm2ddl=validate`. No ordering, renames or data-loss concerns. ~1-1.5k LOC on top of
  A. High value for teams that hand-write Q-classes or edit generated ones.
- **B2 migration generation** (`generate`/`push`): ordered ALTERs per dialect, rename detection
  (Drizzle prompts interactively; a Maven goal cannot, so it needs rename hints), destructive-change
  safety, SQLite table rebuilds, Oracle/SQL Server ALTER quirks, normalization of defaults and type
  aliases (`int4` vs `integer`, `now()` vs `CURRENT_TIMESTAMP`) to avoid phantom diffs. Atlas solves
  normalization with a dev database; we would need the same. Realistically 4-8k LOC and a permanent
  long tail. Output could be Flyway `V<n>__<desc>.sql` files or a Liquibase changelog.
- Snapshot mode (Drizzle-style JSON of the model committed next to migrations) lets `generate` run
  without a database; the snapshot format becomes a compatibility surface.

### C. Declarative, codegen-free table DSL

A `Table<T>` base class (new module, extends `RelationalPathBase<T>`) whose column factories both
create the path and record DDL metadata, so declaration, DDL source and query type are one object:

```java
public class QUser extends Table<QUser> {
  public static final QUser user = new QUser("user");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());
  public final StringPath email = varchar("email", 255, c -> c.notNull().unique());
  public final DateTimePath<Instant> createdAt = timestamptz("created_at", c -> c.notNull().defaultNow());
  public final NumberPath<Long> orgId = bigint("org_id", c -> c.notNull());

  public final PrimaryKey<QUser> pk = primaryKey(id);
  public final ForeignKey<QOrg> orgFk = foreignKey(orgId).references(() -> QOrg.org.id).onDelete(CASCADE);

  public QUser(String variable) {
    super(QUser.class, variable, "public", "users");
    index("users_org_idx", orgId);
  }
}
```

- Pros: the actual Drizzle/Exposed experience; no APT, no live DB to start a project; typed vendor
  columns (`jsonb(..)`, `vector(.., 1536)`, `geometry(..)`) can live in the optional modules; a Kotlin
  builder on top of `querydsl-kotlin` gives an Exposed-like feel. `querydsl:export` could gain a mode
  that emits this DSL (= `drizzle-kit pull`).
- Cons: API design surface (naming, how vendor types plug in, alias instances re-registering
  metadata, static-init cycles for self/mutual FKs, hence the `Supplier` in `references`); two ways
  to declare a table on one line; does nothing by itself without A/B.
- Size: ~3-5k LOC with tests, plus docs and a Kotlin flavour.

### D. Integrate with Atlas instead of building a diff engine

- D1, **external schema loader** (recommended): Atlas runs any program that prints DDL; our A goal or a
  tiny `main` (`java -cp ... com.querydsl.sql.schema.Ddl --templates PostgreSQLTemplates --package
  com.acme.db`) is that program. Atlas then does `migrate diff`, `schema apply`, linting, drift
  detection, using a dev database for normalization. ~300 LOC plus a documented `atlas.hcl`, a docs
  page, and an example project. Optionally upstream an entry/guide to Atlas' ORM list (as
  Hibernate/Drizzle have).
- D2, emit Atlas HCL directly: avoids DDL parsing but couples us to Atlas' HCL schema; no gain over D1.
- Same idea for **Liquibase**: a `LiquibaseChangelogWriter` (create-only) or, more ambitious, a
  `liquibase-querydsl` extension modelled on `liquibase-hibernate` that exposes Q-classes as a
  snapshot source so `liquibase diff-changelog` works. Larger (~2k LOC) and ties us to Liquibase
  internals.
- Pros: we stay a query library; best-in-class planning/linting comes free; works for all Atlas
  dialects. Cons: Atlas is a Go binary with a commercial tier (some lint/drift features are paid), so it
  cannot be the only path; still needs A.

### Recommendation and order

1. Prerequisite metadata + **A** (PostgreSQL, MySQL/MariaDB, H2) + **D1** docs and example. Smallest
   slice that is genuinely useful: "schema as code with Atlas or Flyway as the engine".
2. **B1** `schema-check` (drift detection, build-time and runtime).
3. **C** on 8.x.
4. **B2** only if users ask for an all-Java pipeline after A/D1 ship; prefer Liquibase/Flyway output
   formats over our own runner, and never build a migration history table.

## 4. Branch split

`master` must pass japicmp against 7.8; new modules and goals are fine, and protected/added methods on
existing classes are additive. Every master change is later ported to 8.x with
`scripts/apply-upstream-patch.py` into the `fluentq-*` layout, so new code should be easy to port.

| Piece | Branch | Why |
|---|---|---|
| `ColumnMetadata` / `RelationalPathBase` additions, opt-in codegen flag | master | Additive; both lines need it |
| `querydsl-sql-schema` (model, readers, DDL writer), Maven goals `schema-ddl`, `schema-check` | master | New module; self-contained package `com.querydsl.sql.schema` ports to `fluentq.sql.schema` as a near-pure rename, so `apply-upstream-patch.py` conflicts stay minimal |
| Custom-type DDL names in json/spatial/vector/fulltext extensions | master | Additive extension code |
| Atlas loader docs and example | master (docs) | No API |
| Declarative `Table` DSL (C), Kotlin flavour, `export` emitting the DSL | 8.x | Primary authoring model for fluentQ; API design wants freedom; it can still be backported additively later if it settles |
| Schema metadata emitted by default in generated Q-classes | 8.x | Changes generated output by default |
| Deprecate/replace `CreateTableClause`, unify r2dbc template copies | 8.x (remove), master (deprecate only) | Removal is breaking |
| Migration generation (B2), if ever | 8.x first | Large and opinionated; let it mature on the major line |

Porting tip: keep the master work in new files and touch existing files only for the small additive
hooks, so each port is mostly `git mv` plus package rename rather than three-way merges in
`MetaDataExporter`.

## 5. Prior art on the JVM

- **jOOQ.** `DSLContext.ddl(Schema)` renders DDL from its meta model; `Meta` can be built from JDBC,
  from DDL scripts (`DDLDatabase` codegen parses SQL files with its parser) or from generated classes,
  and `Meta.migrateTo(Meta)` computes a diff (its migrations feature is still marked experimental).
  Worth borrowing: one meta model with many sources, and the "codegen from DDL scripts without a live
  DB" idea (a `DDLDatabase` equivalent for `querydsl:export` would be a nice companion).
- **Exposed** (Kotlin). `object Users : Table()` with `varchar("name", 50).nullable().default(..)`,
  `index`, `uniqueIndex`, `check` is the closest JVM analogue of option C. `SchemaUtils.create`/
  `createMissingTablesAndColumns` gave way to the `exposed-migration` module
  (`MigrationUtils.statementsRequiredForDatabaseMigration`, `generateMigrationScript`), i.e. they
  also concluded that "auto-update the DB" should become "emit a script for Flyway".
- **Hibernate.** `hibernate.hbm2ddl.auto` (`create`, `update`, `validate`), `SchemaMigrator`,
  `SchemaValidator`, and the JPA 3.2 `SchemaManager` (`create/drop/validate/truncate`). Our B1 is the
  `validate` mode; `update` is widely considered unsafe for production, which argues against B2's
  `push` outside dev. JPA users of Querydsl already get this from their provider, so this effort
  should target `querydsl-sql`/`querydsl-r2dbc`.
- **Liquibase.** `snapshot`, `diff`, `diff-changelog`, `generate-changelog`; the `liquibase-hibernate`
  extension exposes the entity model as a database so `diff-changelog` works from code. That pattern
  (option D, Liquibase flavour) is a known-good template for "our model as a diff source".
- **Flyway.** Versioned SQL/Java migrations and history table; no diffing in the open source edition.
  The natural consumer of A (baseline script) and B2 (next `V<n>__*.sql`).
- **Atlas** providers for Hibernate and GORM show the loader contract in practice: a tiny program that
  prints DDL. That is the cheapest integration of all.

## 6. Risks

- **Dialect long tail.** Identity syntax, type names, quoting and case folding (Oracle/H2 upper-case,
  PostgreSQL lower-case), `ALTER` capabilities. Mitigate by starting with three dialects and testing
  every renderer by executing its output against the existing Docker Compose databases.
- **Round-trip fidelity and phantom diffs.** Generated Q-classes lose information today; a diff against
  JDBC metadata will report false positives on defaults and type aliases. Mitigate with the opt-in
  metadata flag, normalization rules per dialect, and leaning on Atlas' dev-database normalization.
- **Two sources of truth.** Teams that both run `querydsl:export` and hand-edit Q-classes will fight
  the tool. Docs must state a direction per project (DB-first with `export`, or code-first with
  `schema-ddl`), as Drizzle does with its workflow options.
- **Scope creep into a migration tool.** Owning history tables, rollbacks and locking is a different
  product; stop at emitting files for Flyway/Liquibase/Atlas.
- **Snapshot format as API.** If B2 adopts Drizzle-style snapshots, their JSON format must be versioned
  like a public API.
- **Compatibility on master.** Changing `ColumnMetadata.equals`, generated-code defaults, or
  `CreateTableClause` behaviour would trip japicmp or users; keep all of it opt-in on master.
- **Porting cost.** Edits inside `MetaDataExporter`/`MetaDataSerializer` conflict with 8.x; keep them
  small and put logic in new classes.

## 7. Phase 1 design: declarative schema on master

Decision: build on `master` (additive, japicmp against 7.8), including the Drizzle-style
declaration and code generation. This supersedes the branch split in section 4: option C moves to
master; only breaking follow-ups (generated-code defaults, removing `CreateTableClause`) stay on 8.x.

The review changed several details below. The implementation follows the review; where this
section disagrees, the review wins:

- **Dialect.** `DdlDialect` is an explicit input: an interface with constants, plus `dialect=`
  on the Maven goal. It is never inferred from the templates class, and code never names a
  special templates class.
- **Overrides.** Per-dialect overrides are `c.typeName(DdlDialect.X, "...")`.
- **Columns.** Columns are nullable unless `notNull()`; there is no `nullable()`. Every column
  factory also has an overload without the spec lambda.
- **Foreign keys.** FKs are registered with `createForeignKey`. The target string is a
  *property* name, resolved when the schema is read.
- **`TableDefinition`.** It is per-instance, plain serializable data, and the model is keyed by
  `SchemaAndTable`.
- **Row type.** `T` stays free. `Table<QOrder>` breaks `selectFrom(...).fetch()`, so the row
  type is a record.
- **Pull.** `export` sets `MetadataExporterConfig.isSchemaDsl()` (a default method). Vendor
  types map through `SchemaTypeMappings`, which the module `Extension`s register. FK rules
  live on `ForeignKeyData`.
- **Phase 2.** Atlas first, then a validate-only `schema-check`. There will be no migration
  generator of our own.

"Code generation" is read as two directions around one declaration:

- **Forward:** the table class is the source of truth. `schema-ddl` renders DDL from it (also the
  Atlas external-schema program). The class *is* a `RelationalPathBase`, so it is queried directly with
  no APT step. Generating a classic Q-class from it would duplicate it, so v1 does not; the only
  artefact worth generating forward later is a row record for projections (open question 6).
- **Backward (`pull`):** `export` emits the declarative class from a live database instead of the
  classic Q-class.

### The DSL

```java
import static com.querydsl.sql.schema.ForeignKeyAction.CASCADE;

import com.querydsl.core.types.dsl.DateTimeExpression;
import com.querydsl.core.types.dsl.DateTimePath;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.core.types.dsl.StringPath;
import com.querydsl.spatial.PointPath;
import com.querydsl.sql.ForeignKey;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;
import com.querydsl.sql.spatial.SpatialColumns;
import com.querydsl.sql.vector.VectorColumns;
import com.querydsl.vector.VectorPath;
import io.github.openfeign.querydsl.sql.json.JsonColumns;
import io.github.openfeign.querydsl.sql.json.JsonPath;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.locationtech.jts.geom.Point;

public class QOrder extends Table<QOrder> {

  public static final QOrder order = new QOrder("o");

  public final NumberPath<Long> id = bigint("id", c -> c.identity());
  public final NumberPath<Long> customerId = bigint("customer_id", c -> c.notNull());
  public final StringPath status = varchar("status", 20, c -> c.notNull().defaultValue("NEW"));
  public final NumberPath<BigDecimal> total = numeric("total", 12, 2, c -> c.notNull());
  public final DateTimePath<OffsetDateTime> createdAt =
      timestamptz("created_at", c -> c.notNull().defaultExpr(DateTimeExpression.currentTimestamp()));
  public final JsonPath attributes = column("attributes", JsonColumns.jsonb(), c -> c.nullable());
  public final VectorPath embedding = column("embedding", VectorColumns.vector(1536), c -> c.nullable());
  public final PointPath<Point> shipTo = column("ship_to", SpatialColumns.point(4326), c -> c.nullable());

  public final PrimaryKey<QOrder> pk = primaryKey("pk_order", id);
  public final ForeignKey<QCustomer> customerFk =
      foreignKey("fk_order_customer", customerId, QCustomer.class, "id", fk -> fk.onDelete(CASCADE));

  public QOrder(String variable) {
    super(QOrder.class, variable, "shop", "orders");
    index("ix_order_customer_created", customerId, createdAt.desc());
    uniqueIndex("ux_order_embedding_null", id).where(embedding.isNull());
    check("ck_order_total", total.goe(BigDecimal.ZERO));
  }
}
```

Querying needs nothing generated, because `QOrder` is a `RelationalPathBase<QOrder>`:

```java
List<Tuple> rows = queryFactory.select(order.id, order.total, customer.name)
    .from(order)
    .join(customer).on(order.customerFk.on(customer))
    .where(order.status.eq("PAID"), order.attributes.hasKey("gift"))
    .orderBy(order.embedding.cosineDistance(probe).asc())
    .limit(10)
    .fetch();
```

The codegen path is `mvn querydsl:export -DschemaDsl=true` against a live database, which writes
classes like the one above. Those generated classes are queried the same way.

Notes on the shape:

- Column factories (`bigint`, `varchar`, `numeric`, `text`, `bool`, `date`, `timestamp`,
  `timestamptz`, `uuid`, `bytes`, generic `column(name, ColumnType, spec)`) create the path with the
  existing `createNumber`/`createString`/... and call the existing `addMetadata(path, ColumnMetadata)`.
  So `getColumns()`, `getMetadata(path)`, serialization and `SQLQuery` all work unchanged. The spec
  lambda keeps every field a single expression with no terminal `.build()`.
- Constraints are declared in the constructor body, where the fields are already initialised. Checks and
  partial-index predicates are Querydsl predicates rendered with `Configuration.setUseLiterals(true)`;
  `checkSql(name, "...")` is the raw escape hatch. Defaults accept a literal (`defaultValue`) or an
  expression (`defaultExpr`).
- `foreignKey(name, local, QCustomer.class, "id", spec)` returns a normal `ForeignKey<QCustomer>`
  through the existing constructor. The target is resolved lazily (by the class's static instance)
  when rendering, so mutually referencing tables do not hit static-init cycles.
- The schema is dialect-neutral (no `pgTable`/`mysqlTable` split). Types resolve per dialect at render
  time. `c.typeName(PostgreSQLTemplates.class, "citext")` overrides one dialect.

### Relation to `RelationalPathBase` / `ColumnMetadata`

- `Table<T> extends RelationalPathBase<T>` in the new module. It adds a `TableDefinition` (columns'
  `ColumnDefinition`s, PK/FK names and actions, indexes, checks, comment) beside the metadata
  `RelationalPathBase` already keeps. `ColumnMetadata` still carries name, JDBC type, size, digits and
  nullability, so plain Querydsl code sees an ordinary Q-class.
- `SchemaReader.read(RelationalPath<?>...)` builds the dialect-neutral model. For a `Table` it uses the
  full definition. For any classic generated or hand-written Q-class it falls back to `ColumnMetadata`
  plus PK/FK. That fallback is lossy (no defaults, indexes or FK targets), and the docs say so.
- No changes to `RelationalPathBase`, `ColumnMetadata`, `ForeignKey`, `PrimaryKey`, `SQLTemplates` or
  `CreateTableClause`.

### Modules and goals

| Module | Change |
|---|---|
| `querydsl-libraries/querydsl-sql-schema` (new) | `Table`, `ColumnType`, `ColumnSpec`, `ForeignKeyAction`, `TableDefinition`, schema model, `SchemaReader`, `DdlRenderer` + per-dialect `DdlDialect`, `SchemaDdl` (runtime API and `main` for Atlas). Depends on `querydsl-sql` only. |
| `querydsl-sql-json`, `-vector`, `-spatial`, `-fulltext` | New `JsonColumns`, `VectorColumns`, `SpatialColumns`, `FullTextColumnTypes` (tsvector) classes; `querydsl-sql-schema` as a `provided`/`optional` dependency, the same pattern they use for `querydsl-sql-codegen` today |
| `querydsl-sql-codegen` | New `SchemaTableSerializer` (emits the DSL) and `SchemaMetadataReader` (a `TableMetadataReader` reading `TYPE_NAME`, `COLUMN_DEF`, `IS_AUTOINCREMENT`, `getIndexInfo`, FK update/delete rules). Selected through the existing `serializerClass` hook, so `MetadataExporterConfig` is untouched |
| `querydsl-maven-plugin` | New goal `schema-ddl` (process-classes; `packages`/`classes`, `templates`, `outputFile`, `delimiter`). The `export` goal gains `schemaDsl` (sets the serializer and reader). Mojos are excluded from japicmp |
| `querydsl-bom`, docs | New artifact entry; `docs/guides/schema-as-code.md`, an Atlas `atlas.hcl` example |

### Type names from json/spatial/vector/fulltext

Master keeps the special-templates design (`PGvectorTemplates extends PostgreSQLTemplates`,
`PostGISTemplates`, `PostgreSQLJsonTemplates`, ...). The schema module does not touch it. A
`ColumnType<P>` bundles a path factory, Java type, JDBC type, and a
`String ddlType(DdlDialect dialect)`. `DdlDialect` is derived from the templates' class hierarchy
(`PGvectorTemplates` is an `instanceof PostgreSQLTemplates`, so it maps to POSTGRESQL). Each optional
module ships its own `ColumnType`s:

| Column type | PostgreSQL | MySQL | MariaDB | H2 |
|---|---|---|---|---|
| `JsonColumns.jsonb()` / `json()` | `jsonb` / `json` | `json` | `json` | `json` |
| `VectorColumns.vector(n)` | `vector(n)` (pgvector) | `VECTOR(n)` | `VECTOR(n)` | unsupported, fails fast |
| `SpatialColumns.point(srid)` / `geometry(srid)` | `geometry(Point,srid)` | `POINT SRID srid` | `POINT REF_SYSTEM_ID=srid` | `GEOMETRY(POINT, srid)` |
| `FullTextColumnTypes.tsvector()` | `tsvector` | unsupported | unsupported | unsupported |

Index methods (`using gin`, `FULLTEXT`, `using hnsw (embedding vector_cosine_ops)`) are an
`index(...).using(IndexMethod)` option. v1 renders GIN/GiST/HNSW for PostgreSQL and FULLTEXT for MySQL
and MariaDB.

### japicmp risks and how they are avoided

- New modules: the root pom sets `ignoreMissingOldVersion=true`, so they are not compared.
- `querydsl-sql`: **no edits**. Everything lives in the new module, using only the existing protected
  and public API (`createNumber`, `addMetadata`, `createPrimaryKey`, the public `ForeignKey`
  constructor).
- Optional modules: only new classes, plus a `provided` dependency. Adding classes is compatible.
- `querydsl-sql-codegen`: new classes only. No method is added to the `MetadataExporterConfig`
  interface (that would break implementers); the DSL is selected through `getSerializerClass()`.
- `querydsl-maven-plugin`: excluded from japicmp. New mojo parameters default to today's behaviour.
- Behaviour: `export` output is byte-identical unless `schemaDsl=true`. The existing codegen
  expectation tests must stay green unchanged.
- Remaining risk: `Table` subclasses `RelationalPathBase`, so a later 7.x protected addition there
  could clash with a DSL method name. Keep DSL method names distinct from `create*`/`add*`.

### Dialects in v1

PostgreSQL (including PostGIS and pgvector), MySQL 8.4/9, MariaDB 11, and H2 2.x, the last for fast
tests and Testcontainers-free fixtures. Every renderer test runs the generated DDL against the
Docker Compose database for that dialect and then reads it back with JDBC metadata. Next candidates
are SQL Server, Oracle and SQLite; the `DdlDialect` design leaves room for them, but they are not
promised.

### Porting to 8.x

- Everything is in new files under `querydsl-libraries/querydsl-sql-schema` or in new classes of
  existing modules. `scripts/apply-upstream-patch.py` rewrites `querydsl-libraries/querydsl-` to
  `fluentq-libraries/fluentq-`, `com/querydsl` and `io/github/openfeign/querydsl` to `fluentq`, and
  artifactIds to `fluentq-*`. That makes the port a mechanical apply plus `git merge -s ours`. Hand-fix
  the module list in `fluentq-libraries/pom.xml`, the BOM, and doc prose (the script rewrites
  `Querydsl` to `FluentQ`).
- No compat wrapper is needed in the 8.x `querydsl/` legacy tree, because the module has no 7.x users
  to migrate.
- Land each master PR as one squash commit so each port is one script run. The only shared-file
  touches are the parent pom, the BOM, the json/vector/spatial/fulltext poms, and the mojo.
- On 8.x, follow `AGENTS.md` at the root. Follow-ups there: `export` defaults to the DSL, classic
  codegen gains the definition metadata, and `CreateTableClause` is removed.

### Size, as a PR train

| PR | Content | Rough LOC (main + test) |
|---|---|---|
| 1 | `querydsl-sql-schema`: `Table` DSL, model, `SchemaReader`, `DdlRenderer` for 4 dialects, `SchemaDdl` | 3-3.5k |
| 2 | `ColumnType`s in json/vector/spatial/fulltext + index methods | 0.8-1k |
| 3 | `schema-ddl` goal, Atlas example, docs guide | 0.6-0.8k |
| 4 | `export -DschemaDsl=true` (serializer, metadata reader, expectation tests per dialect) | 1.5-2k |

Total is about 6-7k lines over four reviewable PRs. A drift check (`schema-check`) and migration
generation are phase 2.

### Open questions

1. Column declaration style: spec lambda (`bigint("id", c -> c.identity())`, proposed) or a builder
   with a terminal call (`bigint("id").identity().path()`)?
2. FK target: class plus column-name string (proposed, no init cycles), or a lazy supplier
   `references(() -> QCustomer.customer.id)` that is type-safe but more machinery?
3. Base-class name and package: `com.querydsl.sql.schema.Table` collides with `jakarta.persistence.Table`
   in mixed code bases. Alternatives are `SchemaTable` and `TableDef`.
4. Dialect-neutral declarations (proposed) or Drizzle-style per-dialect bases (`PgTable`, `MySqlTable`)
   that reject unsupported types at compile time?
5. Should `export` also be able to enrich *classic* Q-classes with the definition metadata, so existing
   users get faithful `schema-ddl` without switching style? That is more codegen surface on master.
6. Forward codegen: generate row records (`OrderRow`) from `Table` classes? APT cannot evaluate the
   spec lambdas, so this would be a post-compile goal and a second compile pass. Proposed: not in v1.
7. Is H2 the right fourth dialect, or should it be SQLite or SQL Server for users?
8. Kotlin flavour on top of `querydsl-kotlin`: v1 or later?
9. Phase 2 scope: our own `schema-check`, or rely on Atlas for diff, lint and drift and stop there?
