package fluentq.sql.spatial;

import static fluentq.sql.SQLDialects.findDialectsContributedBy;
import static fluentq.sql.SQLDialects.findRegisteredServiceClassNames;
import static fluentq.sql.spatial.SpatialDialects.buildWithOnlySpatialExtension;
import static org.assertj.core.api.Assertions.assertThat;

import fluentq.codegen.Extension;
import fluentq.core.types.Operator;
import fluentq.spatial.SpatialOps;
import fluentq.sql.Configuration;
import fluentq.sql.H2Templates;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.MySQLTemplates;
import fluentq.sql.OracleTemplates;
import fluentq.sql.PostgreSQLTemplates;
import fluentq.sql.SQLServer2008Templates;
import fluentq.sql.SQLServer2012Templates;
import fluentq.sql.SQLServerTemplates;
import fluentq.sql.SQLTemplates;
import fluentq.sql.SQLTemplatesExtension;
import fluentq.sql.SchemaAndTable;
import fluentq.sql.TeradataTemplates;
import org.geolatte.geom.Geometry;
import org.junit.jupiter.api.Test;

class SpatialTemplatesExtensionTest {

  private static String getConfiguredTemplate(SQLTemplates templates, Operator operator) {
    return String.valueOf(new Configuration(templates).getTemplates().getTemplate(operator));
  }

  @Test
  void registersForTheSupportedDialectsOnly() {
    assertThat(
            findDialectsContributedBy(
                new SpatialTemplatesExtension(),
                templates ->
                    templates.getCustomTypes().stream()
                        .anyMatch(type -> type.getReturnedClass().equals(Geometry.class))))
        .containsExactlyInAnyOrder(
            H2Templates.class,
            MariaDBTemplates.class,
            MySQLTemplates.class,
            OracleTemplates.class,
            PostgreSQLTemplates.class,
            SQLServer2008Templates.class,
            SQLServer2012Templates.class,
            SQLServerTemplates.class,
            TeradataTemplates.class);
  }

  @Test
  void registersItsServicesWithServiceLoader() {
    assertThat(findRegisteredServiceClassNames(SQLTemplatesExtension.class))
        .contains("fluentq.sql.spatial.SpatialTemplatesExtension");
    assertThat(findRegisteredServiceClassNames(Extension.class))
        .contains("fluentq.sql.spatial.SpatialSupport", "fluentq.spatial.apt.SpatialSupport");
  }

  @Test
  void plainTemplatesDiscoverTheExtension() {
    assertThat(getConfiguredTemplate(new PostgreSQLTemplates(), SpatialOps.AREA))
        .isEqualTo("ST_Area({0})");
  }

  @Test
  void contributesDialectSpecificPatterns() {
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(PostgreSQLTemplates.builder()),
                SpatialOps.DISTANCE_SPHEROID))
        .isEqualTo("ST_Distance_Spheroid({0}, {1})");
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(MySQLTemplates.builder()),
                SpatialOps.NUM_INTERIOR_RING))
        .isEqualTo("ST_NumInteriorRings({0})");
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(MariaDBTemplates.builder()),
                SpatialOps.DISTANCE_SPHERE))
        .isEqualTo("ST_Distance_Sphere({0}, {1})");
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(H2Templates.builder()), SpatialOps.AREA))
        .isEqualTo("ST_Area({0})");
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(SQLServer2012Templates.builder()), SpatialOps.X))
        .isEqualTo("{0}.STX");
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(SQLServer2008Templates.builder()), SpatialOps.AREA))
        .isEqualTo("{0}.STArea()");
    assertThat(
            getConfiguredTemplate(
                buildWithOnlySpatialExtension(TeradataTemplates.builder()),
                SpatialOps.DISTANCE_SPHERE))
        .isEqualTo("{0}.ST_SPHERICALDISTANCE({1})");
  }

  @Test
  void teradataRedirectsSpatialMetadataTables() {
    var configuration =
        new Configuration(buildWithOnlySpatialExtension(TeradataTemplates.builder()));

    assertThat(configuration.getOverride(new SchemaAndTable("public", "spatial_ref_sys")))
        .isEqualTo(new SchemaAndTable("sysspatial", "spatial_ref_sys"));
  }
}
