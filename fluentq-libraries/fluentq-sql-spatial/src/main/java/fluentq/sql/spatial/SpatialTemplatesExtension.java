/*
 * Copyright 2015, The FluentQ Team (http://www.fluentq.com/team)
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
package fluentq.sql.spatial;

import com.google.auto.service.AutoService;
import fluentq.spatial.GeometryExpression;
import fluentq.spatial.SpatialOps;
import fluentq.sql.CockroachDBTemplates;
import fluentq.sql.H2Templates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.OracleTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2005Templates;
import fluentq.sql.SQLServer2008Templates;
import fluentq.sql.SQLServerTemplates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SchemaAndTable;
import fluentq.sql.SingleStoreTemplates;
import fluentq.sql.TeradataTemplates;
import fluentq.sql.types.StringAsObjectType;
import java.util.function.Consumer;

/** Adds the {@link SpatialOps} patterns and the geometry types to the supported dialects. */
@AutoService(SQLTemplatesExtension.class)
public final class SpatialTemplatesExtension implements SQLTemplatesExtension {

  @Override
  public void register(Registry registry) {
    Consumer<Contribution> sqlServerSpatialContribution =
        c ->
            c.addCustomType(SQLServerGeometryType.DEFAULT)
                .add(SpatialTemplatesSupport.getSpatialOps("ST", false))
                .add(SpatialOps.X, "{0}.STX")
                .add(SpatialOps.Y, "{0}.STY")
                .add(SpatialOps.M, "{0}.M")
                .add(SpatialOps.Z, "{0}.Z")
                .add(SpatialOps.SRID, "{0}.STSrid");
    registry
        .registerDialect(
            PostgreSQLTemplates.class,
            c ->
                c.addCustomType(PGgeometryType.DEFAULT)
                    .addCustomType(JtsGeometryType.DEFAULT)
                    .add(SpatialTemplatesSupport.getSpatialOps(true))
                    .add(SpatialOps.DISTANCE_SPHERE, "ST_Distance_Sphere({0}, {1})")
                    .add(SpatialOps.DISTANCE_SPHEROID, "ST_Distance_Spheroid({0}, {1})"))
        .excludeDialect(CockroachDBTemplates.class)
        .registerDialect(
            MySQLTemplates.class,
            c ->
                c.addCustomType(MySQLWkbType.DEFAULT)
                    .add(SpatialTemplatesSupport.getSpatialOps(true))
                    .add(SpatialOps.NUM_INTERIOR_RING, "ST_NumInteriorRings({0})"))
        .registerDialect(
            MariaDBTemplates.class,
            c ->
                c.addCustomType(MySQLWkbType.DEFAULT)
                    .add(SpatialTemplatesSupport.getSpatialOps(true))
                    .add(SpatialOps.NUM_INTERIOR_RING, "ST_NumInteriorRings({0})")
                    .add(SpatialOps.DISTANCE_SPHERE, "ST_Distance_Sphere({0}, {1})"))
        .excludeDialect(SingleStoreTemplates.class)
        .registerDialect(
            H2Templates.class,
            c ->
                c.addCustomType(H2GISWkbType.DEFAULT)
                    .add(SpatialTemplatesSupport.getSpatialOps(true)))
        .registerDialect(SQLServerTemplates.class, sqlServerSpatialContribution)
        .excludeDialect(SQLServer2005Templates.class)
        .registerDialect(SQLServer2008Templates.class, sqlServerSpatialContribution)
        .registerDialect(
            TeradataTemplates.class,
            c ->
                c.addCustomType(GeometryWktClobType.DEFAULT)
                    .bindTypeToColumns(
                        StringAsObjectType.DEFAULT, path -> path instanceof GeometryExpression<?>)
                    .addTableOverride(
                        new SchemaAndTable("public", "geometry_columns"),
                        new SchemaAndTable("sysspatial", "geometry_columns"))
                    .addTableOverride(
                        new SchemaAndTable("public", "spatial_ref_sys"),
                        new SchemaAndTable("sysspatial", "spatial_ref_sys"))
                    .add(SpatialTemplatesSupport.getSpatialOps(false))
                    .add(SpatialOps.DISTANCE_SPHERE, "{0}.ST_SPHERICALDISTANCE({1})")
                    .add(SpatialOps.DISTANCE_SPHEROID, "{0}.ST_SPHEROIDALDISTANCE({1})"))
        .registerDialect(OracleTemplates.class, c -> c.addCustomType(SDOGeometryType.DEFAULT));
  }
}
