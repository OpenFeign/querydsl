package fluentq.sql.spatial;

import fluentq.sql.SQLTemplates;

public final class SpatialDialects {

  private SpatialDialects() {}

  public static SQLTemplates buildWithOnlySpatialExtension(SQLTemplates.Builder builder) {
    return builder
        .withoutDiscoveredExtensions()
        .withExtensions(new SpatialTemplatesExtension())
        .build();
  }
}
