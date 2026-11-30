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
package com.querydsl.sql.spatial;

import static com.querydsl.sql.spatial.QPlace.place;
import static org.assertj.core.api.Assertions.assertThat;

import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.DdlGenerator;
import org.junit.jupiter.api.Test;

class SpatialSchemaTest {

  @Test
  void rendersGeometryColumnsAndGistIndexOnPostGIS() {
    assertThat(DdlGenerator.of(DdlDialect.POSTGRESQL).createStatements(place))
        .containsExactly(
            """
            create table ddl_place (
              id bigint not null,
              "location" geometry(Point, 4326) not null,
              area geometry(Polygon, 4326),
              route geometry(LineString),
              shape geometry,
              constraint pk_ddl_place primary key (id)
            )""",
            "create index ix_ddl_place_location on ddl_place using gist (\"location\")");
  }

  @Test
  void rendersSridAndSpatialIndexOnMySQL() {
    assertThat(DdlGenerator.of(DdlDialect.MYSQL).createStatements(place))
        .containsExactly(
            """
            create table ddl_place (
              id bigint not null,
              location point srid 4326 not null,
              area polygon srid 4326,
              route linestring,
              shape geometry,
              constraint pk_ddl_place primary key (id)
            )""",
            "create spatial index ix_ddl_place_location on ddl_place (location)");
  }

  @Test
  void rendersGeometryColumnsAndSpatialIndexOnH2() {
    assertThat(DdlGenerator.of(DdlDialect.H2).createStatements(place))
        .containsExactly(
            """
            create table ddl_place (
              id bigint not null,
              location geometry(point, 4326) not null,
              area geometry(polygon, 4326),
              route geometry(linestring),
              shape geometry,
              constraint pk_ddl_place primary key (id)
            )""",
            "create spatial index ix_ddl_place_location on ddl_place (location)");
  }

  @Test
  void rendersRefSystemIdOnMariaDB() {
    assertThat(DdlGenerator.of(DdlDialect.MARIADB).createStatements(place))
        .first()
        .asString()
        .contains("location point ref_system_id=4326 not null");
  }
}
