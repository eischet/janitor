// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.dao;

import com.eischet.dbxs.DatabaseConnection;
import com.eischet.dbxs.SimplePreparedStatement;
import com.eischet.dbxs.exceptions.DatabaseError;
import com.eischet.dbxs.results.SimpleResultSet;
import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.errors.glue.JanitorGlueException;
import com.eischet.janitor.api.types.JAssignable;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.*;
import com.eischet.janitor.logging.JanitorLogger;
import com.eischet.janitor.api.types.StringMappedEnum;
import com.eischet.janitor.orm.entity.OrmEntity;
import com.eischet.janitor.orm.ref.*;
import com.eischet.janitor.orm.sql.ColumnTypeHint;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.sql.SQLException;
import java.util.NoSuchElementException;

/** Static helpers for reading and writing entity properties from and to database columns, shared by the DAO implementations. */
public class CommonDao {

    protected static final JanitorLogger log = JanitorLogger.getLogger(CommonDao.class);

    /**
     * Reads the value of a column from the current row of a result set, and assigns it to a property.
     * Columns that refer to other entities are turned into foreign keys.
     * @param collection the DAO collection, used to resolve the DAO of a referenced entity
     * @param columnName the name of the column, for error messages
     * @param conn the database connection
     * @param assignableProperty the property to assign the value to
     * @param rs the result set, positioned at the row to read
     * @param columnTypeHint the type of the column
     * @param lookupType the class name of the referenced entity if the column holds a foreign key, otherwise null
     * @param hostNullable whether the property accepts null values
     * @throws SQLException on database errors
     * @throws JanitorGlueException if the value cannot be assigned
     */
    public static void readProperty(final OrmDaoCollection<?> collection,
                                    final String columnName,
                                    final DatabaseConnection conn,
                                    final JAssignable assignableProperty,
                                    final SimpleResultSet rs,
                                    final @NotNull ColumnTypeHint columnTypeHint,
                                    final @Nullable String lookupType,
                                    final @Nullable Boolean hostNullable) throws SQLException, JanitorGlueException {
        if (lookupType != null) {
            final @Nullable Long longValue = rs.getLongInstance();
            if (longValue == null) {
                assignableProperty.assign(Janitor.NULL);
            } else {
                assignableProperty.assign(ForeignKeyInteger.createWithForce(longValue, collection.getDao(lookupType)));
            }
        } else {
            try {
                assignableProperty.assign(switch (columnTypeHint) {
                    // ints and decimals require special attention: can the underlying Java field cope with <null>? Not if it's a primitive,
                    // so in case that nullability is not actively proclaimed, we will assume that the field is NOT nullable to be on the safe side.
                    case INT -> {
                        if (hostNullable == Boolean.TRUE) {
                            yield Janitor.nullableInteger(rs.getLongInstance());
                        } else {
                            yield Janitor.integer(rs.getLong());
                        }
                    }
                    case DECIMAL -> {
                        if (hostNullable == Boolean.TRUE) {
                            yield Janitor.nullableFloatingPoint(rs.getDoubleInstance());
                        } else {
                            yield Janitor.floatingPoint(rs.getDouble());
                        }
                    }
                    // we do not bother with boolean fields, translating 0 into false.
                    case BIT -> Janitor.toBool(rs.getLong() > 0);
                    // only "y" (case-insensitively) counts as true; anything else, including null, is false.
                    case BOOL_CHAR -> Janitor.toBool("y".equalsIgnoreCase(rs.getString()));
                    case CLOB -> Janitor.nullableString(rs.readClob());
                    case NCLOB -> Janitor.nullableString(rs.readNationalClob());
                    case VARCHAR, NVARCHAR -> Janitor.nullableString(rs.getString());
                    case DATETIME -> Janitor.nullableDateTime(rs.getLocalDateTime());
                    case DATE -> Janitor.nullableDate(rs.getLocalDate());
                });
            } catch (RuntimeException e) {
                if (e instanceof NullPointerException) {
                    log.warn("runtime error reading column {} with type {}; guess: you forgot to mark a column as HOST_NULLABLE, but the column can be NULL", columnName, columnTypeHint);
                    throw e;
                } else {
                    log.warn("runtime error reading column {} with type {}", columnName, columnTypeHint);
                    throw e;
                }
            }
        }
    }

    /**
     * Reads a column of the current row into the property of an entity, according to its mapping. Like
     * {@link #readProperty}, but a reference column that holds the mapping's {@link ColumnMapping#getNullReferenceId()} is read as
     * a reference to nothing, just like NULL.
     * @param collection the DAO collection, used to resolve the DAO of a referenced entity
     * @param conn the database connection
     * @param mapping how the column is mapped
     * @param assignableProperty the property to assign the value to
     * @param rs the result set, positioned at the row to read
     * @throws SQLException on database errors
     * @throws JanitorGlueException if the value cannot be assigned
     */
    public static void readColumn(final OrmDaoCollection<?> collection,
                                  final DatabaseConnection conn,
                                  final ColumnMapping<?> mapping,
                                  final JAssignable assignableProperty,
                                  final SimpleResultSet rs) throws SQLException, JanitorGlueException {
        if (mapping.getReferenceType() != null && mapping.getNullReferenceId() != null) {
            final @Nullable Long longValue = rs.getLongInstance();
            if (longValue == null || longValue.equals(mapping.getNullReferenceId())) {
                assignableProperty.assign(Janitor.NULL);
            } else {
                assignableProperty.assign(ForeignKeyInteger.createWithForce(longValue, collection.getDao(mapping.getReferenceType())));
            }
            return;
        }
        readProperty(collection, mapping.getColumn(), conn, assignableProperty, rs, mapping.getType(), mapping.getReferenceType(), mapping.getHostNullable());
    }

    /**
     * Binds the value of an entity's property to the next parameter of a prepared statement, according to its mapping.
     * <p>
     * References are written as the id they point to, without loading the entity. A reference to nothing is written as the mapping's
     * {@link ColumnMapping#getNullReferenceId()}, or as NULL if there is none. A reference by short code is looked up on the given
     * connection, so it also finds entities that were inserted in the same transaction; if there is no such entity, this fails instead
     * of writing NULL. Other columns are written by {@link #writeProperty}.
     * </p>
     * @param conn the database connection
     * @param className the name of the entity class, for error messages
     * @param mapping how the column is mapped
     * @param property what the mapping's handler returned for the entity
     * @param ps the statement to bind the value to
     * @throws SQLException if the value cannot be bound
     */
    public static void writeColumn(final DatabaseConnection conn,
                                   final String className,
                                   final ColumnMapping<?> mapping,
                                   final JanitorObject property,
                                   final SimplePreparedStatement ps) throws SQLException {
        // The handler returns the property wrapped for assignment; unpacking the wrapper yields the value. Unpacking a reference itself
        // would resolve it, which costs a query and turns a reference that cannot be resolved into NULL.
        if (!mapping.isReference()) {
            writeProperty(conn, className, mapping.getColumn(), mapping.getField(), property.janitorUnpack(), ps, mapping.getType());
            return;
        }
        final JanitorObject value = property instanceof ForeignKey<?> ? property : property.janitorUnpack();
        if (value == Janitor.NULL || value instanceof ForeignKey<?> reference && isNothing(reference, mapping)) {
            writeNullReference(mapping, ps);
        } else if (value instanceof ForeignKeyString<?> byKey) {
            if (byKey.getKey().isBlank()) {
                writeNullReference(mapping, ps);
                return;
            }
            final OrmEntity target;
            try {
                target = byKey.resolve(conn).orElse(null);
            } catch (DatabaseError e) {
                throw new SQLException("foreign key resolution failed for '" + byKey.getKey() + "' of field '" + mapping.getField() + "' / column '" + mapping.getColumn() + "' in class '" + className + "'", e);
            }
            if (target == null) {
                throw new SQLException("there is no " + byKey.getReferencedEntityClassName() + " '" + byKey.getKey() + "' for field '" + mapping.getField() + "' / column '" + mapping.getColumn() + "' in class '" + className + "'");
            }
            ps.addLong(target.getId());
        } else if (value instanceof ForeignKey<?> reference) {
            ps.addLong(reference.getId()); // by id, search result or the entity itself: all know the id without a lookup
        } else if (value instanceof JNumber number) {
            ps.addLong(number.toLong());
        } else {
            throw new SQLException("cannot write " + value + " as a reference for field '" + mapping.getField() + "' / column '" + mapping.getColumn() + "' in class '" + className + "'");
        }
    }

    /**
     * Whether a reference is written as "no reference". Without a configured null reference id, only the null reference itself is: a
     * reference to the id 0 is written as 0, as it always was.
     */
    private static boolean isNothing(final ForeignKey<?> reference, final ColumnMapping<?> mapping) {
        return reference instanceof ForeignKeyNull<?> || mapping.getNullReferenceId() != null && reference.isNull();
    }

    private static void writeNullReference(final ColumnMapping<?> mapping, final SimplePreparedStatement ps) throws SQLException {
        if (mapping.getNullReferenceId() != null) {
            ps.addLong(mapping.getNullReferenceId());
        } else {
            ps.addNullInteger();
        }
    }

    /**
     * Binds the value of a property to the next parameter of a prepared statement, according to the column type.
     * @param conn the database connection
     * @param className the name of the entity class, for error messages
     * @param column the name of the column
     * @param field the name of the property
     * @param propertyValue the value to write
     * @param ps the statement to bind the value to
     * @param columnTypeHint the type of the column
     * @throws SQLException if the value cannot be bound
     */
    public static void writeProperty(final DatabaseConnection conn,
                                     final String className,
                                     final String column,
                                     final String field,
                                     final JanitorObject propertyValue,
                                     final SimplePreparedStatement ps,
                                     final @NotNull ColumnTypeHint columnTypeHint) throws SQLException {
        switch (columnTypeHint) {
            case INT -> {
                if (propertyValue instanceof JNumber number) {
                    ps.addLong(number.toLong());
                    return;
                }
                if (propertyValue == Janitor.NULL) {
                    ps.addNullNumber();
                    return;
                }
                if (propertyValue instanceof ForeignKeyInteger<?> ifk) {
                    ps.addLong(ifk.getId());
                    return;
                } else if (propertyValue instanceof ForeignKeySearchResult<?> fksr) {
                    ps.addLong(fksr.getId());
                    return;
                } else if (propertyValue instanceof ForeignKeyIdentity<?> ifk) {
                    ps.addLong(ifk.getId());
                    return;
                } else if (propertyValue instanceof ForeignKeyNull<?>) {
                    ps.addNullInteger();
                    return;
                } else if (propertyValue instanceof ForeignKeyString<?> fkInstance) {
                    if (fkInstance.getKey().isBlank()) {
                        ps.addNullNumber();
                        return;
                    }
                    try {
                        ps.addLong(fkInstance.resolve(conn).orElseThrow().getId());
                        return;
                    } catch (DatabaseError | NullPointerException | NoSuchElementException e) {
                        throw new SQLException("foreign key resolution failed for '" + fkInstance.getKey() + "' of field '" + field + "' / column '" + column + "' in class '" + className + "'", e);
                    }
                }
            }
            case DECIMAL -> {
                if (propertyValue instanceof JNumber number) {
                    ps.addDouble(number.toDouble());
                    return;
                }
                if (propertyValue == JNull.NULL) {
                    ps.addNullNumber();
                    return;
                }
            }
            case VARCHAR, NVARCHAR, CLOB, NCLOB -> {
                if (propertyValue instanceof JString str) {
                    switch (columnTypeHint) {
                        case CLOB -> ps.addClob(str.janitorToString());
                        case NCLOB -> ps.addNationalClob(str.janitorToString());
                        default -> ps.addString(str.janitorToString());
                    }
                    return;
                }
                if (propertyValue == JNull.NULL) {
                    ps.addNullString();
                    return;
                }
                if (propertyValue instanceof StringMappedEnum strMappedEnum) {
                    ps.addString(strMappedEnum.getStringRepresentation());
                    return;
                }
            }
            case BIT -> {
                if (propertyValue instanceof JBool jbool) {
                    ps.addInt(jbool.janitorGetHostValue() ? 1 : 0);
                    return;
                }
                if (propertyValue == JNull.NULL) {
                    ps.addNullInteger();
                    return;
                }
            }
            case BOOL_CHAR -> {
                if (propertyValue instanceof JBool jbool) {
                    ps.addString(jbool.janitorGetHostValue() ? "y" : "n");
                    return;
                }
                if (propertyValue == JNull.NULL) {
                    ps.addNullString();
                    return;
                }
            }
            case DATETIME -> {
                if (propertyValue instanceof JDateTime dateTime) {
                    ps.addLocalDateTime(dateTime.janitorGetHostValue());
                    return;
                }
                if (propertyValue == JNull.NULL) {
                    ps.addLocalDateTime(null);
                    return;
                }
            }
            case DATE -> {
                // TODO: dbxs could possibly support a "Date" in addition to "DateTime", to serve the JDBC driver better.
                if (propertyValue instanceof JDate date) {
                    ps.addLocalDateTime(date.janitorGetHostValue().atStartOfDay());
                    return;
                }
                if (propertyValue == JNull.NULL) {
                    ps.addLocalDateTime(null);
                    return;
                }
            }
        }
        log.warn("Invalid combination: property value {} with column type {} on column {} / field {}", propertyValue, columnTypeHint, column, field);
    }



}
