package fluentq.sql;

import fluentq.core.QueryFlag;
import java.util.function.UnaryOperator;

/** Dialect syntax used by {@link RowLockingQuery} */
public record RowLockingSyntax(
    QueryFlag forUpdateFlag,
    QueryFlag forShareFlag,
    boolean forShareSupported,
    QueryFlag noWaitFlag,
    UnaryOperator<String> identifierQuoter) {}
