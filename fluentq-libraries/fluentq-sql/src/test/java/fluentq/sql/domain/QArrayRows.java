package fluentq.sql.domain;

import static fluentq.core.types.PathMetadataFactory.forVariable;

import fluentq.core.types.dsl.NumberPath;
import fluentq.sql.ColumnMetadata;
import fluentq.sql.RelationalPathBase;
import fluentq.sql.SQLArrayPath;
import java.sql.Types;

public class QArrayRows extends RelationalPathBase<QArrayRows> {

  private static final long serialVersionUID = 6187351038211337154L;

  public static final QArrayRows arrayRows = new QArrayRows("a");

  public final NumberPath<Integer> id = createNumber("id", Integer.class);

  public final SQLArrayPath<Integer[], Integer> tags = createSQLArray("tags", Integer[].class);

  public final SQLArrayPath<String[], String> names = createSQLArray("names", String[].class);

  public QArrayRows(String variable) {
    super(QArrayRows.class, forVariable(variable), "PUBLIC", "ARRAY_ROWS");
    addMetadata(id, ColumnMetadata.named("ID").withIndex(1).ofType(Types.INTEGER).notNull());
    addMetadata(tags, ColumnMetadata.named("TAGS").withIndex(2).ofType(Types.ARRAY));
    addMetadata(names, ColumnMetadata.named("NAMES").withIndex(3).ofType(Types.ARRAY));
  }
}
