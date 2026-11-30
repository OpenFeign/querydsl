package fluentq.sql.spatial.suites;

import static fluentq.sql.spatial.SpatialDialects.buildWithOnlySpatialExtension;

import fluentq.sql.Connections;
import fluentq.sql.H2Templates;
import fluentq.sql.spatial.SpatialBase;
import fluentq.sql.suites.AbstractSuite;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;

@Tag("fluentq.core.testutil.H2")
public class H2LiteralsSuiteTest extends AbstractSuite {

  @Nested
  class Spatial extends SpatialBase {}

  @BeforeAll
  public static void setUp() throws Exception {
    Connections.initH2();
    Connections.initConfiguration(
        buildWithOnlySpatialExtension(H2Templates.builder().newLineToSingleSpace()));
    Connections.getConfiguration().setUseLiterals(true);
  }
}
