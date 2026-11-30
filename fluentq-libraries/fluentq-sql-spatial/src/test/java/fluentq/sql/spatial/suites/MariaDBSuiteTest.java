package fluentq.sql.spatial.suites;

import static fluentq.sql.spatial.SpatialDialects.buildWithOnlySpatialExtension;

import fluentq.sql.Connections;
import fluentq.sql.MariaDBTemplates;
import fluentq.sql.spatial.SpatialBase;
import fluentq.sql.suites.AbstractSuite;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;

@Tag("fluentq.core.testutil.MariaDB")
public class MariaDBSuiteTest extends AbstractSuite {

  @Nested
  class Spatial extends SpatialBase {}

  @BeforeAll
  public static void setUp() throws Exception {
    Connections.initMariaDB();
    Connections.initConfiguration(
        buildWithOnlySpatialExtension(MariaDBTemplates.builder().newLineToSingleSpace()));
  }
}
