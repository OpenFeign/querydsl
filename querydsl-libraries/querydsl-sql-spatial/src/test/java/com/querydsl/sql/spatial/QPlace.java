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

import com.querydsl.core.Tuple;
import com.querydsl.core.types.dsl.NumberPath;
import com.querydsl.spatial.GeometryPath;
import com.querydsl.spatial.LineStringPath;
import com.querydsl.spatial.PointPath;
import com.querydsl.spatial.PolygonPath;
import com.querydsl.sql.PrimaryKey;
import com.querydsl.sql.schema.Table;
import java.util.List;
import org.geolatte.geom.Geometry;
import org.geolatte.geom.LineString;
import org.geolatte.geom.Point;
import org.geolatte.geom.Polygon;

public class QPlace extends Table<Tuple> {

  public static final QPlace place = new QPlace("pl");

  public final NumberPath<Long> id = bigint("id");

  public final PointPath<Point> location =
      column("location", SpatialColumnTypes.point(4326), c -> c.notNull());

  public final PolygonPath<Polygon> area = column("area", SpatialColumnTypes.polygon(4326));

  public final LineStringPath<LineString> route = column("route", SpatialColumnTypes.lineString(0));

  public final GeometryPath<Geometry> shape = column("shape", SpatialColumnTypes.geometry(0));

  public final PrimaryKey<Tuple> pk = primaryKey("pk_ddl_place", id);

  public QPlace(String variable) {
    super(Tuple.class, variable, null, "ddl_place");
    index(
        "ix_ddl_place_location",
        List.of(location),
        index -> index.using(SpatialIndexMethod.SPATIAL));
  }
}
