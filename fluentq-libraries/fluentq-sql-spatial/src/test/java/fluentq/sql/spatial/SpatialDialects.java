package fluentq.sql.spatial;

import fluentq.sql.SQLTemplates;

public final class SpatialDialects {

  private SpatialDialects() {}

  public static SQLTemplates spatial(SQLTemplates.Builder builder) {
    return builder.withoutExtensions().with(new SpatialTemplatesExtension()).build();
  }
}
