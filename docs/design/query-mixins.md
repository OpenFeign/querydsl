---
layout: default
title: Query mix-ins (design)
nav_exclude: true
---

# Replacing deep `extends` chains with interface mix-ins

Status: implemented on `8.x` (fluentQ) in a single PR; sections 3 to 6 describe what landed.
Inventory measured on `origin/8.x` at `0640410f7`.

## TL;DR

- **Feasible, worth it selectively.** The deep chains mix two things: a *state + execution
  spine* (query mixin, configuration, connection, listeners, union state) and *stateless
  feature layers* (dialect flags, locking, RETURNING, MySQL-style insert variants). Only the
  second kind can become default methods, and it is also where the real duplication lives.
- **Biggest payoff is JDBC/R2DBC deduplication, not depth.** `AbstractMySQLQuery` and
  `AbstractR2DBCMySQLQuery` differ in 7 lines out of ~237; `AbstractSQLServerQuery` vs its
  R2DBC twin in 4 lines; `AbstractPostgreSQLQuery` vs `AbstractR2DBCPostgreQuery` only in the
  constructor signature. `ProjectableSQLQuery` vs `ProjectableR2DBCQuery` differ in ~104 of
  ~570 lines. One mix-in per dialect, implemented by both the JDBC and the R2DBC query,
  deletes the twins.
- **Not worth it:** collapsing the core spine (`QueryBase` → `FetchableQueryBase` →
  `FetchableSubQueryBase`), the JPA/Hibernate execution classes, collections, Lucene,
  Cassandra and Mongo. They are state-heavy or already shallow, and `equals`/`hashCode`/
  `toString` cannot be default methods.
- **Shipped as one PR:** every SQL dialect (JDBC and R2DBC where a twin exists), row
  locking, DISTINCT ON, RETURNING, the generified `MySQLCompatibleQueryFactory` and the shared
  join/with/flag operations (`SQLJoinOps`).

## 1. Inventory

Depth = number of `extends` edges from the root class to the leaf.

### 1.1 SQL queries (JDBC, `fluentq-sql`)

```
QueryBase<Q>                                  core   state: queryMixin
 └ FetchableQueryBase<T,Q>                    core   no state
    └ FetchableSubQueryBase<T,Q>              core   state: SubQueryExpression mixin
       └ ProjectableSQLQuery<T,Q & Query<Q>>  sql    state: configuration, union, firstUnionSubQuery, unionAll
          └ AbstractSQLQuery<T,Q>             sql    state: conn/connProvider, listeners, useLiterals,
             │                                       statementOptions, parentContext, lastCell
             ├ SQLQuery<T>                                      depth 5
             ├ DuckDBQuery<T>          (+qualify)               depth 5
             ├ AbstractPostgreSQLQuery<T,C>  (no state)
             │  ├ PostgreSQLQuery<T>                            depth 6
             │  └ CockroachDBQuery<T>  (+asOfSystemTime, has a field)  depth 6
             ├ AbstractMySQLQuery<T,C>       (constants only)
             │  └ MySQLQuery<T>                                 depth 6
             ├ AbstractOracleQuery<T,C>      (constants only)
             │  └ OracleQuery<T>                                depth 6
             ├ AbstractSQLServerQuery<T,C>   (no state)
             │  └ SQLServerQuery<T>                             depth 6
             └ AbstractTeradataQuery<T,C>    (constructors only, no methods)
                └ TeradataQuery<T>                              depth 6
```

What each level adds:

| Level | State | Behaviour |
|---|---|---|
| `QueryBase` | `queryMixin` | 15 one-line delegations (`where`, `groupBy`, `having`, `orderBy`, `limit`, `offset`, `restrict`, `set`, `distinct`), `equals`/`hashCode`/`toString` |
| `FetchableQueryBase` | none | `fetch()` via `iterate()`, `fetchFirst()` via `limit(1).fetchOne()`, `transform`, protected `uniqueResult`, final `equals` |
| `FetchableSubQueryBase` | `SubQueryExpression` adapter | the subquery-as-expression API (`eq`, `in`, `exists`, `lt`, ...), final `hashCode`, `getMetadata`, `accept`, `getType` |
| `ProjectableSQLQuery` | `configuration`, union state | 41 `return queryMixin.xxx(...)` delegations (`from`, all join flavours, `on`), `with`/`withRecursive`, `union*`, `addFlag*`, `tableSample`, `lateral`, serialization (`serialize`, `getSQL`, `toString`), `clone(Q)` |
| `AbstractSQLQuery` | JDBC connection, listeners, statement options | execution (`iterate`, `fetch`, `fetchResults`, `fetchCount`, `getResults`), listener plumbing, `forUpdate`/`forShare`, `statementOptions`/`fetchSize`, `as(alias)` |
| `AbstractPostgreSQLQuery` | none | `noWait`, `of`, `distinctOn`, a no-op `forShare` override |
| `AbstractMySQLQuery` | `protected static final` flag strings | 16 flag methods (`bigResult`, `straightJoin`, `withRollup`, `useIndex`, `into*`, ...) |
| `AbstractOracleQuery` | `protected static final` flag strings | `connectBy*`, `startWith`, `orderSiblingsBy` |
| `AbstractSQLServerQuery` | none | `tableHints` |
| `AbstractTeradataQuery` | none | constructors only |
| leaves | none (CockroachDB: `asOfSystemTimeFlag`) | constructors, `clone(Connection)`, the `T`-changing `select(...)` overloads |

### 1.2 SQL queries (R2DBC, `fluentq-r2dbc`, depends on `fluentq-sql`)

```
QueryBase → ReactiveFetchableQueryBase → ReactiveFetchableSubQueryBase
  → ProjectableR2DBCQuery → AbstractR2DBCQuery
      ├ R2DBCQuery                                  depth 5
      ├ AbstractR2DBCPostgreQuery → R2DBCPostgreQuery    depth 6
      ├ AbstractR2DBCMySQLQuery   → R2DBCMySQLQuery      depth 6
      └ AbstractR2DBCSQLServerQuery → R2DBCSQLServerQuery depth 6
```

Every dialect layer is a near-verbatim copy of its JDBC twin (see TL;DR numbers);
`R2DBCCommonQuery` is a copy of `SQLCommonQuery` with a handful of changed signatures
(`R2DBCRelationalFunctionCall` instead of `RelationalFunctionCall`, `from(Expression...)`).

### 1.3 SQL DML clauses

```
AbstractSQLClause<C>       state: configuration, listeners, useLiterals, context, connection
 ├ AbstractSQLInsertClause<C>   state: entity, metadata, batches, columns, values, queryString...
 │   └ SQLInsertClause                         depth 2 (non-generic leaf, self-type ends here)
 │       ├ MySQLReplaceClause                  depth 3
 │       └ CockroachDBUpsertClause             depth 3
 ├ AbstractSQLUpdateClause<C> → SQLUpdateClause      depth 2
 ├ AbstractSQLDeleteClause<C> → SQLDeleteClause      depth 2
 ├ SQLMergeClause, SQLMergeUsingClause               depth 1
 └ SetQueryBandClause (Teradata)                      depth 1
```

R2DBC mirrors it (`AbstractR2DBCClause` → insert/update/delete → `R2DBCInsertClause` →
`R2DBCMyReplaceClause`), but with heavier divergence (reactive execution, no RETURNING,
no ON CONFLICT): 240–470 differing lines per class, so clause dedup is not cheap.

RETURNING (`returning(Expression)`, `returning(Expression...)`) exists on all three JDBC
insert/update/delete clauses, each with its own serializer and listener notification.
ON CONFLICT (`onConflict`, `onConflictOnConstraint`) lives on `AbstractSQLInsertClause` and
calls the package-private `setOnConflict`.

### 1.4 Query factories

```
SQLCommonQueryFactory<Q, D, U, I, M>   (interface)
 └ AbstractSQLQueryFactory<Q>   state: configuration, connection supplier
     ├ SQLQueryFactory → SingleStoreQueryFactory (+ MySQLCompatibleQueryFactory)  depth 2
     ├ MySQLQueryFactory (+ MySQLCompatibleQueryFactory)                         depth 1
     └ PostgreSQL/Oracle/SQLServer/Teradata/CockroachDB/DuckDBQueryFactory         depth 1
R2DBCCommonQueryFactory → AbstractR2DBCQueryFactory → R2DBC{MySQL,Postgre,Server}QueryFactory
                       → (r2dbc) AbstractSQLQueryFactory → R2DBCQueryFactory
```

Factories are already shallow. `MySQLCompatibleQueryFactory` is the precedent: an
interface with abstract `insert`/`getConnection`/`getConfiguration` and default
`insertIgnore`/`insertOnDuplicateKeyUpdate`/`replace`. `R2DBCMySQLQueryFactory` re-implements
the same methods by hand because the interface is hard-wired to `SQLInsertClause`.

### 1.5 JPA / Hibernate (`fluentq-jpa`)

```
QueryBase → FetchableQueryBase → FetchableSubQueryBase
  → JPAQueryBase<T,Q>      state: JPAQueryMixin (shadows QueryBase.queryMixin), templates
      ├ AbstractJPAQuery → JPAQuery                 depth 5
      ├ AbstractHibernateQuery → HibernateQuery     depth 5
      └ JPASubQuery                                 depth 4
  → ProjectableSQLQuery → fluentq.jpa.AbstractSQLQuery (native-query mixin)
      ├ AbstractJPASQLQuery → JPASQLQuery           depth 6
      └ AbstractHibernateSQLQuery → HibernateSQLQuery depth 6
```

`AbstractJPAQuery` and `AbstractHibernateQuery` are execution engines over different
APIs (EntityManager vs Session/StatelessSession) holding hints, handlers, sessions,
fetch size, timeout. `JPAQueryBase` already *is* the shared layer (30 join delegations).
DML clauses (`JPA*Clause`, `Hibernate*Clause`) implement interfaces directly, depth 0.

### 1.6 Other backends

| Module | Chain | Depth | Notes |
|---|---|---|---|
| collections | `QueryBase → FetchableQueryBase → AbstractCollQuery → CollQuery` | 3 | state: iterables, engine |
| lucene | `AbstractLuceneQuery → LuceneQuery / TypedQuery` | 1 | own private `QueryMixin`, re-implements `where/limit/offset/orderBy/set` |
| mongodb (legacy) | `AbstractMongodbQuery → MorphiaQuery` | 1 | own private `QueryMixin`, same re-implementation |
| mongodb (document) | `AbstractMongodbQuery → AbstractFetchableMongodbQuery` | 1 | same again |
| cassandra | `CassandraQuery` flat; clauses `AbstractCassandraClause → AbstractConditionalClause → CassandraDelete/UpdateClause` | 0 / 2 | no `QueryMixin` at all |
| kotlin | extension functions on expressions only | – | no query subclasses |
| scala | `trait SQL` instantiates `SQLQuery`/`SQL*Clause` | – | consumer only |

### 1.7 Where the self type `Q extends X<Q>` is load-bearing

- Every fluent method returns `Q`; without it chaining loses the concrete type.
- The dialect layer's `C extends AbstractPostgreSQLQuery<T, C>` exists **only** so that
  `CockroachDBQuery` can inherit PostgreSQL methods that return `CockroachDBQuery`. A
  generic mix-in interface does exactly this without a class.
- `ProjectableSQLQuery<T, Q extends ProjectableSQLQuery<T, Q> & Query<Q>>` and the same on
  R2DBC: the intersection is consumed by `UnionImpl`.
- Clauses: `C extends AbstractSQLInsertClause<C>` is consumed by `SQLOnConflict<C>` /
  `SQLOnConflictUpdate<C>` to return to the insert clause.
- Factories use `Q` as "the query type", not a self type.
- The leaf `select(Expression<U>)` changes `T` (`PostgreSQLQuery<T>` → `PostgreSQLQuery<U>`).
  Java has no higher-kinded types, so this cannot be expressed generically in any interface
  or base class; it stays on every leaf (and on every dialect factory's `select*`).

## 2. State vs behaviour

Default methods cannot hold state, cannot be `protected`, `final` or `synchronized`, and
cannot implement `equals`/`hashCode`/`toString`. Interface fields are `public static final`.

| Level | Must stay in a class | Could become default methods | Core accessor needed |
|---|---|---|---|
| `QueryBase` | `queryMixin`, `equals`/`hashCode`/`toString` | the 15 delegations | `queryMixin()` (new public) |
| `FetchableQueryBase` | final `equals` | `fetch`, `fetchFirst`, `transform` | none (`iterate`, `limit`, `fetchOne` already public) |
| `FetchableSubQueryBase` | expression adapter, final `hashCode` | `eq`/`ne`/`lt`/`in`/... | `getMetadata()` (public) + an adapter |
| `ProjectableSQLQuery` | configuration, union state, serialization, `clone(Q)` | 41 join/from/on delegations, `with*`, `addFlag*`, `tableSample`, `lateral` | `queryMixin()` |
| `AbstractSQLQuery` | everything JDBC | `forUpdate`, `forShare` | `templates()` |
| dialect layers | CockroachDB `asOfSystemTimeFlag` | everything else | MySQL/Oracle/SQLServer/DuckDB: none beyond public `addFlag`/`addJoinFlag`/`addFlag(QueryFlag)`; PostgreSQL: `templates()` |
| SQL clauses | everything | `returning(Expression...)` overload only | – |
| `MySQLCompatibleQueryFactory` | – | already defaults | already has `insert`, `getConnection`, `getConfiguration` |
| JPA engines | everything | – | – |

## 3. Design as implemented

### 3.1 Principles

1. Keep a **shallow state spine**; push **stateless features** into interfaces.
2. One mix-in per *dialect* (`PostgreSQLQueryOps`), composed from *feature* mix-ins
   (`DistinctOn`, `RowLocking`).
3. A mix-in depends on a tiny **core interface**, never on a class.
4. The JDBC and the R2DBC query implement the same dialect mix-in.

### 3.2 Core interfaces (`fluentq-sql`, package `fluentq.sql`)

- `SQLQueryFeatures<Q>`: the only abstract member is `@ApiStatus.Internal QueryMixin<Q>
  queryMixin()`; `addFlag` (4 overloads) and `addJoinFlag` (2 overloads) are defaults.
- `SQLJoinOps<Q> extends SQLQueryFeatures<Q>`: defaults for `from(SubQueryExpression, Path)`,
  the `EntityPath`, `SubQueryExpression` and `ForeignKey` variants of
  `join`/`innerJoin`/`leftJoin`/`rightJoin`/`fullJoin`, `on` and `with`. `withRecursive` is
  only declared here: the serializer recognises the `RECURSIVE` marker by identity and JDBC
  and R2DBC each have their own `SQLTemplates.RECURSIVE`, so each class keeps its
  three-line implementation.
- `SQLCommonQuery<Q>` and `R2DBCCommonQuery<Q>` extend `SQLJoinOps<Q>` and only add their
  own `from(...)` varargs and the `RelationalFunctionCall` / `R2DBCRelationalFunctionCall`
  joins, as defaults. The ~350 lines of duplicated javadoc now exist once.
- `ProjectableSQLQuery` and `ProjectableR2DBCQuery` implement `queryMixin()` and drop all
  of the above; they keep state, union, serialization, `withRecursive`, and (JDBC only)
  `crossJoin`, `lateral` and `tableSample`.

`SQLJoinOps` and the public `queryMixin()` were optional in the analysis. They are
included: `getMetadata()` already hands out the mutable `QueryMetadata`, so a public
`queryMixin()` (marked `@ApiStatus.Internal`) exposes little that was not reachable, and in
exchange about 300 lines of code and javadoc stop being duplicated between JDBC and R2DBC.

### 3.3 Feature and dialect mix-ins

| Interface | Package | Methods | Implemented by |
|---|---|---|---|
| `RowLocking<Q>` | `fluentq.sql` | `forUpdate`, `forShare`, `forShare(boolean)` | `AbstractSQLQuery`, `AbstractR2DBCQuery` |
| `DistinctOn<Q>` | `fluentq.sql` | `distinctOn` | via `PostgreSQLQueryOps` |
| `PostgreSQLQueryOps<Q>` | `fluentq.sql.postgresql` | `noWait`, `of` (+ `RowLocking`, `DistinctOn`) | `AbstractPostgreSQLQuery`, `AbstractR2DBCPostgreQuery` (so `PostgreSQLQuery`, `CockroachDBQuery`, `R2DBCPostgreQuery`) |
| `MySQLQueryOps<Q>` | `fluentq.sql.mysql` | the 16 MySQL flag methods | `AbstractMySQLQuery`, `AbstractR2DBCMySQLQuery` |
| `OracleQueryOps<Q>` | `fluentq.sql.oracle` | `connectBy*`, `startWith`, `orderSiblingsBy` | `AbstractOracleQuery` |
| `SQLServerQueryOps<Q>` | `fluentq.sql.mssql` | `tableHints` | `AbstractSQLServerQuery` |

`RowLocking` needs the dialect's lock flags. Instead of a `templates()` accessor typed to
one of the two unrelated `SQLTemplates` classes (`fluentq.sql` and `fluentq.r2dbc`), it
declares `@ApiStatus.Internal RowLockingFlags rowLockingFlags()`, a record of the FOR UPDATE,
FOR SHARE and NOWAIT flags plus the identifier quoter, built from the templates by
`AbstractSQLQuery` and `AbstractR2DBCQuery`. No `SQLTemplates` or `Configuration` file
changed.

Flag strings are inlined in the defaults. The shells keep their `protected static final`
constants for subclasses; no new public constants appear.

Not moved, on purpose:

- R2DBC SQL Server: `fluentq.r2dbc.mssql` has its own copies of `SQLServerTableHints` and
  `SQLServerGrammar`. Implementing `SQLServerQueryOps` would change the parameter type of
  `R2DBCSQLServerQuery.tableHints`, and adding an overload makes `tableHints()` with no
  arguments ambiguous. Unifying those enums is a separate, breaking change.
- `DuckDBQuery.qualify` and `CockroachDBQuery.asOfSystemTime`: one implementer each, and
  `asOfSystemTime` keeps state (the flag it replaces).

### 3.4 Self type

`Q` is threaded from the leaf (`PostgreSQLQuery<T>`) into the class spine
(`AbstractSQLQuery<T, Q>`) and into every mix-in (`PostgreSQLQueryOps<Q>`). Defaults return
`Q` through `QueryMixin`, which already holds the self reference, so no public `self()`
was needed.

### 3.5 DML and factories

- `fluentq.sql.dml.ReturningClause`: abstract `returning(Expression<T>)`, default
  `returning(Expression<?>...)`; implemented by the three `AbstractSQL*Clause`s.
- `fluentq.sql.dml.FlaggedClause<C>`: `addFlag(Position, String)` and
  `addFlag(Position, Expression)`; implemented by `AbstractSQLInsertClause` and
  `AbstractR2DBCInsertClause`.
- `MySQLCompatibleQueryFactory<I extends FlaggedClause<I>>`: the insert variants as
  defaults over `I insert(RelationalPath)`. `MySQLQueryFactory` and
  `SingleStoreQueryFactory` implement it with `SQLInsertClause` and keep `replace`;
  `R2DBCMySQLQueryFactory` implements it with `R2DBCInsertClause` and drops its copies.
- ON CONFLICT stays on `AbstractSQLInsertClause`: a default needs the package-private
  `setOnConflict` to become public, and only JDBC has it.
- Dialect factories stay classes: `select*` overloads change `T` (no HKT).

### 3.7 Explicitly out of scope

`QueryBase`/`FetchableQueryBase`/`FetchableSubQueryBase`, JPA/Hibernate engines,
collections, Lucene, Mongo, Cassandra. A shared `MixinBackedQuery<Q>` with default
`where/limit/offset/orderBy/set` could serve `QueryBase`, Lucene and both Mongo bases
(~10 methods copied 4 times), but it would spread the public `queryMixin()` beyond SQL;
low value.

### 3.8 Effect on `querydsl/` compat layer, Kotlin and Scala

- `scripts/generate-compat-wrappers.py` copies every fluentQ source file into
  `com.querydsl.*` with package rewriting and `@Deprecated` (it is a source copy, not a
  delegation layer, despite what `docs/migration-8.md` says). New interfaces are picked up
  automatically; the `@Deprecated` injection already matches `interface`. No generator
  change is needed.
- Because the compat layer is a copy, **every structural change also lands in
  `com.querydsl.*`**. Deleting `AbstractPostgreSQLQuery` breaks 7.x users who subclass or
  reference it through the compat artifacts, contradicting "full backwards compatibility".
  So `AbstractPostgreSQLQuery<T, C>` and the other dialect classes stay as
  `@Deprecated(since = "8.0", forRemoval = true)` shells that
  `extends AbstractSQLQuery<T, C> implements PostgreSQLQueryOps<C>`, and the leaves keep
  extending them; remove the shells in 9. Depth only drops when the shells go, but the
  duplication is gone now.
- Kotlin: only expression extensions, no query subclasses; Kotlin calls Java default
  methods transparently. Scala: `trait SQL` only instantiates queries; Scala 2.12+/3 call
  default methods fine. No change in either module.

## 4. Breakage and risk

| Area | Impact |
|---|---|
| Binary compat | Methods move from class to interface: `invokevirtual` call sites in old binaries still resolve (JVM finds the default), but removing an intermediate class breaks any binary that names it. japicmp is skipped on 8.x. |
| Source compat | Subclasses of `Abstract{PostgreSQL,MySQL,Oracle,SQLServer,Teradata}Query` and the R2DBC twins break if the shells are removed. Code that overrides a dialect method keeps compiling. `protected static final` flag constants disappear if moved. |
| Protected exposure | `queryMixin()` and `rowLockingFlags()` are new public methods, both `@ApiStatus.Internal`. `getMetadata()` already exposes the mutable `QueryMetadata` publicly, so the marginal leak is small. `setOnConflict` stays package-private (reason ON CONFLICT stays on the class). |
| `MySQLCompatibleQueryFactory` | Now generic; raw uses compile with an unchecked warning. `replace` moved from the interface to `MySQLQueryFactory`/`SingleStoreQueryFactory`, so code that called it through the interface type must use the factory type. |
| Javadoc / IDE | Defaults appear under "Methods inherited from interface", one hop away; IDE completion is unaffected. Each mix-in needs class-level javadoc listing the dialect. Go-to-definition lands in the interface, not the dialect package, unless mix-ins live in the dialect package (recommended: `fluentq.sql.postgresql.PostgreSQLQueryOps`). |
| Performance | None measurable: defaults are `invokeinterface`, inlined by C2 at monomorphic/bimorphic sites; all of this is query construction, dwarfed by serialization and I/O. |
| Generic noise | Leaves gain an `implements XxxOps<Leaf<T>>` clause; error messages with nested self types get longer. |
| Porting master fixes | Every master change to a moved method no longer applies by path; see section 6. This is the main ongoing cost. |
| Not worth it | Spine and JPA/backends as listed in 3.7: the state cannot move, `equals`/`hashCode`/`toString` cannot be defaults, and `select` cannot be generic. |

## 5. Delivery

The maintainer chose a single PR instead of slices. Follow-ups:

1. Unify `fluentq.r2dbc.mssql.SQLServerTableHints`/`SQLServerGrammar` with the JDBC ones,
   then let `R2DBCSQLServerQuery` implement `SQLServerQueryOps`.
2. Once the `SQLTemplates` rework lands, the two `SQLTemplates` classes could expose
   `RowLockingFlags` directly.
3. 9.0: remove the deprecated dialect shells; leaves then extend `AbstractSQLQuery` /
   `AbstractR2DBCQuery` directly and implement the mix-in.

## 6. Porting master changes after the split

The master→8.x mapping and the `apply-upstream-patch.py` behaviour live in the root
`AGENTS.md` ("Porting master changes after the split"), next to `scripts/split-map.json`,
so agents and humans find them where they port patches. In short: hunks for classes whose
content moved are not applied and are reported as `PORT MANUALLY` with their 8.x targets;
classes that only lost some members are applied with `git apply --reject` and reported as
`PORT MANUALLY` when hunks were rejected; the script then exits with status 2 before
regenerating the compat layer. Rewriting the hunks automatically is not possible: the
target is a different file, the method changes shape (`default`, no `protected`, `Q` instead
of `C`) and the context lines no longer match.
