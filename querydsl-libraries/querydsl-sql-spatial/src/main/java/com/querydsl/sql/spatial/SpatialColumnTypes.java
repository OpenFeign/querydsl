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

import com.querydsl.core.types.Path;
import com.querydsl.core.types.PathMetadata;
import com.querydsl.spatial.GeometryPath;
import com.querydsl.spatial.LineStringPath;
import com.querydsl.spatial.PointPath;
import com.querydsl.spatial.PolygonPath;
import com.querydsl.sql.schema.ColumnType;
import com.querydsl.sql.schema.DdlDialect;
import com.querydsl.sql.schema.UnsupportedDdlException;
import java.io.Serial;
import java.sql.Types;
import java.util.Locale;
import org.geolatte.geom.Geometry;
import org.geolatte.geom.LineString;
import org.geolatte.geom.Point;
import org.geolatte.geom.Polygon;

/**
 * Geometry column types for {@code querydsl-sql-schema} tables; an SRID of 0 leaves the column
 * unconstrained.
 */
public final class SpatialColumnTypes {

  private SpatialColumnTypes() {}

  public static ColumnType<GeometryPath<Geometry>> geometry(int srid) {
    return new SpatialColumnType<>(Shape.GEOMETRY, srid);
  }

  public static ColumnType<PointPath<Point>> point(int srid) {
    return new SpatialColumnType<>(Shape.POINT, srid);
  }

  public static ColumnType<LineStringPath<LineString>> lineString(int srid) {
    return new SpatialColumnType<>(Shape.LINESTRING, srid);
  }

  public static ColumnType<PolygonPath<Polygon>> polygon(int srid) {
    return new SpatialColumnType<>(Shape.POLYGON, srid);
  }

  private enum Shape {
    GEOMETRY("Geometry"),
    POINT("Point"),
    LINESTRING("LineString"),
    POLYGON("Polygon");

    private final String postgis;

    Shape(String postgis) {
      this.postgis = postgis;
    }
  }

  private static final class SpatialColumnType<P extends Path<?>> implements ColumnType<P> {

    @Serial private static final long serialVersionUID = 8384431964211405436L;

    private final Shape shape;

    private final int srid;

    private SpatialColumnType(Shape shape, int srid) {
      this.shape = shape;
      this.srid = srid;
    }

    @SuppressWarnings("unchecked")
    @Override
    public P createPath(PathMetadata metadata) {
      Path<?> path =
          switch (shape) {
            case GEOMETRY -> new GeometryPath<>(Geometry.class, metadata);
            case POINT -> new PointPath<>(Point.class, metadata);
            case LINESTRING -> new LineStringPath<>(LineString.class, metadata);
            case POLYGON -> new PolygonPath<>(Polygon.class, metadata);
          };
      return (P) path;
    }

    @Override
    public int getJdbcType() {
      return Types.OTHER;
    }

    @Override
    public String getDdlTypeName(DdlDialect dialect) {
      var name = shape.name().toLowerCase(Locale.ROOT);
      return switch (dialect.getName()) {
        case "POSTGRESQL", "COCKROACHDB" -> {
          if (srid > 0) {
            yield "geometry(" + shape.postgis + ", " + srid + ")";
          }
          yield shape == Shape.GEOMETRY ? "geometry" : "geometry(" + shape.postgis + ")";
        }
        case "MYSQL" -> srid > 0 ? name + " srid " + srid : name;
        case "MARIADB" -> srid > 0 ? name + " ref_system_id=" + srid : name;
        case "SQLSERVER" -> "geometry";
        case "ORACLE" -> "sdo_geometry";
        case "H2" -> {
          if (srid > 0) {
            yield "geometry(" + name + ", " + srid + ")";
          }
          yield shape == Shape.GEOMETRY ? "geometry" : "geometry(" + name + ")";
        }
        default -> throw new UnsupportedDdlException(dialect, "geometry columns");
      };
    }
  }
}
