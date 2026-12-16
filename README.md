[![Build and Test](https://github.com/OpenFeign/querydsl/actions/workflows/build-and-test.yml/badge.svg?branch=master)](https://github.com/OpenFeign/querydsl/actions/workflows/build-and-test.yml?query=branch%3Amaster) [![codecov](https://codecov.io/gh/OpenFeign/querydsl/graph/badge.svg?token=6yJhkzBRmx)](https://codecov.io/gh/OpenFeign/querydsl) [![Maven Central Version](https://img.shields.io/maven-central/v/io.github.openfeign.querydsl/querydsl-bom?versionPrefix=7)](https://central.sonatype.com/artifact/io.github.openfeign.querydsl/querydsl-bom)

## Querydsl

Querydsl is a framework which enables the construction of type-safe SQL-like queries for multiple backends including JPA, MongoDB and SQL in Java.

Instead of writing queries as inline strings or externalizing them into XML files they are constructed via a fluent API.

## Why forking?

Querydsl is at best stale, at worse dead.  By the time I made this fork, last commit was one year old and last release over 2 years old.

I reach out to the queryDSL team, but, honestly, they don't care.

### Why forking under openfeign?

Well, openfeign is already stabilished and having querydsl under it gives a better idea on how committed I am on keeping the lights on.

### What's next?

Initial goals accomplished.

We now have a stable fork with regular releases.  Patches from community are happening and this project is moving idenpendently.

#### I'm here to help those who help themselves.  

What does it mean?

- If you send a PR, I will review, give an honest feedback, merge as soon I'm happy with it, and release as soon it's practical.
- If you create an issue, well, I'm unlikely to get involved.

I dedicate some of my free time to this project, so I will favor people that are contributing to it.

### What is the endgame?

Get a querydsl project active!  May be as a fork, may be as a wake up call to present querydsl project. If querydsl team gets their act thogether and pick up maintaining the project, this fork will most likely be archived.  If the want my help (which they don't at the present time) I can help.

### I need feature X? Or bug Z fixed?

Well, you will need to get your hands dirty.  I might fix bugs or create features, but mostly when they affect my day job. Sorry, just a single guy here doing free work on spare time.

**Documentation**

Full reference documentation is available at **[openfeign.github.io/querydsl](https://openfeign.github.io/querydsl)**.

**Getting started**

Use these tutorials to get started

* [Querying JPA](https://openfeign.github.io/querydsl/tutorials/jpa)
* [Querying SQL](https://openfeign.github.io/querydsl/tutorials/sql)
* [Querying R2DBC](https://openfeign.github.io/querydsl/tutorials/r2dbc)
* [Querying MongoDB](https://openfeign.github.io/querydsl/tutorials/mongodb)
* [Querying Cassandra](https://openfeign.github.io/querydsl/tutorials/cassandra)
* [Querying Collections](https://openfeign.github.io/querydsl/tutorials/collections)
* [Querydsl Spatial](https://openfeign.github.io/querydsl/tutorials/spatial)
* [Querying in Kotlin](https://openfeign.github.io/querydsl/tutorials/kotlin)
* [Querying in Scala](https://openfeign.github.io/querydsl/tutorials/scala)
* [Migration Guide](https://openfeign.github.io/querydsl/migration)

**Examples**

[Querydsl example projects](https://github.com/OpenFeign/querydsl/tree/master/querydsl-examples)

**Support**

Free support is provided in the [Discussion Section](https://github.com/querydsl/querydsl/discussions) and on [StackOverflow](http://stackoverflow.com/questions/tagged/querydsl).
Please do not post questions as issue. Such issues will be closed immediately.

**How to use**

Import the `querydsl-bom` and declare the modules without a version:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.github.openfeign.querydsl</groupId>
      <artifactId>querydsl-bom</artifactId>
      <version>${querydsl.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>io.github.openfeign.querydsl</groupId>
    <artifactId>querydsl-jpa</artifactId>
  </dependency>
</dependencies>
```

```kotlin
dependencies {
  implementation(platform("io.github.openfeign.querydsl:querydsl-bom:$querydslVersion"))
  implementation("io.github.openfeign.querydsl:querydsl-jpa")
}
```

Security fix releases ship only the modules the advisory affects, plus a new BOM.
A patch version such as `7.8.1` therefore does not exist for every module: the BOM of
that release is what lists the right version of each one. Don't share one version
property across the individual modules.

The same goes for the annotation processor: leave its version out and let the BOM
pick it. `maven-compiler-plugin` 3.12.0 and later does this when
`annotationProcessorPathsUseDepMgmt` is on:

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPathsUseDepMgmt>true</annotationProcessorPathsUseDepMgmt>
    <annotationProcessorPaths>
      <path>
        <groupId>io.github.openfeign.querydsl</groupId>
        <artifactId>querydsl-apt</artifactId>
        <classifier>jakarta</classifier>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```

**How to build**

Querydsl provides releases via public Maven repositories, but you can also build the sources yourself like this

```BASH
$ mvn -Pquickbuild,{projectname} clean install
```
Where projectname is one of the Maven profiles (e.g. `jpa`, `sql`, `mongodb`, etc. or `all`)

For more information visit the [documentation site](https://openfeign.github.io/querydsl).

**Docker Compose setup**

For running tests, a Docker Compose setup is provided. It comes with the following databases:

* Oracle Express Edition 11g
* PostgreSQL 16
* MySQL 5.5.34
* MariaDB 11.8
* Apache Cassandra 5.0
* CockroachDB 26.2
* Cubrid 9.2

You will need to install [Docker] and [docker-compose].

To launch the database containers:

```BASH
$ docker-compose up -d
``` 

All of the databases' default ports are forwarded to the host machine.


**How to contribute**

GitHub pull requests are the way to contribute to Querydsl.

If you are unsure about the details of a contribution, ask on the Querydsl Google Group or create a ticket on GitHub.

[Docker]: https://www.docker.com/products/docker-desktop
[docker-compose]: https://docs.docker.com/compose/

### Slack

If you want to join Slack workspace for Querydsl contributors join by following [this link](https://join.slack.com/t/querydsl/shared_invite/zt-r7ufzz6q-zxIHgpOSSMFvoU3YU4SclQ).
