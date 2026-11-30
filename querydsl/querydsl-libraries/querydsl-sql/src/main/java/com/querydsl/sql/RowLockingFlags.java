package com.querydsl.sql;

import com.querydsl.core.QueryFlag;
import java.util.function.UnaryOperator;

/** Dialect flags used by {@link RowLocking} */
public record RowLockingFlags(
    QueryFlag forUpdate,
    QueryFlag forShare,
    boolean forShareSupported,
    QueryFlag noWait,
    UnaryOperator<String> identifierQuoter) {}
