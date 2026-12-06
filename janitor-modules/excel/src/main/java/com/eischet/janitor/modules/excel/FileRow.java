// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.modules.excel;

import com.eischet.janitor.api.Janitor;
import com.eischet.janitor.api.JanitorScriptProcess;
import com.eischet.janitor.api.errors.runtime.JanitorRuntimeException;
import com.eischet.janitor.api.metadata.ScriptType;
import com.eischet.janitor.api.types.JanitorObject;
import com.eischet.janitor.api.types.builtin.JInt;
import com.eischet.janitor.api.types.builtin.JMap;
import com.eischet.janitor.api.types.builtin.JString;
import com.eischet.janitor.api.types.dispatch.DispatchTable;
import com.eischet.janitor.api.types.dispatch.Dispatcher;
import com.eischet.janitor.api.types.dispatch.HasDispatcher;
import com.eischet.janitor.compiler.JanitorAntlrCompiler;
import org.apache.poi.ss.util.CellReference;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.Unmodifiable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public interface FileRow extends JanitorObject, HasDispatcher<FileRow> {

    DispatchTable<FileRow> DISPATCH = dispatchTable();

    private static DispatchTable<FileRow> dispatchTable() {
        final DispatchTable<FileRow> dispatch = new DispatchTable<>();
        dispatch.setMetaData(Janitor.MetaData.CLASS, "FileRow");
        dispatch.setMetaData(Janitor.MetaData.HELP, "A row of an Excel or CSV file. A reader from excel.read, excel.fromString or "
                + "excel.fromBinary hands them out one by one in a loop: for (row in reader) { ... }. A row offers four ways to read a value. "
                + "row[0] reads the column with that number, counted from 0. "
                + "row[\"Name\"] reads the column with that header; this needs reader.useHeaders() before the loop, which takes the first "
                + "row read (after startAt) as the headers instead of handing it out, and the header must match exactly, including case. "
                + "row.B reads the column with these letters as in Excel (A, B, ..., Z, AA, ...; upper or lower case, at most three letters). "
                + "row.dateB reads column B as a date-time at midnight, for date cells of Excel files; CSV rows always return null there. "
                + "row[...] and row.B return strings or null. In Excel files, empty cells and cells that are neither text nor number "
                + "(formulas, booleans) are null; text has its white space collapsed and trimmed; numbers are cut to whole numbers, so 2.5 "
                + "becomes \"2\" and a date cell gives the day's serial number. In CSV files, the value is the text as written, without "
                + "surrounding quotes. A missing header gives null; a column number beyond the end gives null in Excel files and an error in "
                + "CSV files. asMap() returns all columns by header.");
        dispatch.addMethod("asMap", (self, process, arguments) -> {
            @NotNull final JMap map = Janitor.map();
            self.getHeaders().stream().filter(header -> !header.isEmpty())
                    .forEach(header -> map.put(header, Janitor.nullableString(self.getStringByHeader(header))));
            return map;
        }).setMetaData(Janitor.MetaData.HELP, "asMap(): Returns the row as a map from each header to the value of its column, as strings or null; columns without a header are left out, and the map is empty without reader.useHeaders().")
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.MAP);
        dispatch.addMethod(JanitorAntlrCompiler.INDEXED_GET_METHOD, (self, process, arguments) -> {
            final JanitorObject index = arguments.get(0);
            if (index instanceof JInt integerIndex) {
                return Janitor.nullableString(self.getString(integerIndex.getAsInt()));
            }
            if (index instanceof JString stringIndex) {
                return Janitor.nullableString(self.getStringByHeader(stringIndex.janitorGetHostValue()));
            }
            return Janitor.NULL;
        }).setMetaData(Janitor.MetaData.HELP, "row[index]: The value of the column with the number (from 0) or the header, as a string.")
                .setMetaData(Janitor.MetaData.PARAMETERS, ScriptType.parameters(ScriptType.parameter("index", ScriptType.ANY)))
                .setMetaData(Janitor.MetaData.RETURNS, ScriptType.STRING);
        return dispatch;
    }

    long getRowNum();
    String getString(int index);
    String getStringByHeader(String header);
    Long getLong(int index);
    LocalDateTime getDate(int index);
    @NotNull
    @Unmodifiable List<String> getHeaders();

    default LocalDate getLocalDate(int index) {
        final LocalDateTime input = getDate(index);
        if (input == null) {
            return null;
        }
        return input.toLocalDate();
    }

    @Override
    default FileRow janitorGetHostValue() {
        return this;
    }

    @Override
    @Nullable
    default JanitorObject janitorGetAttribute(JanitorScriptProcess runningScript, String name, final boolean required) throws JanitorRuntimeException {
        final JanitorObject attribute = DISPATCH.dispatch(this, runningScript, name);
        if (attribute != null) {
            return attribute;
        }
        // the columns by their Excel names, e.g. row.B or row.dateB
        if (name != null && name.startsWith("date") && isColumnName(name.substring(4))) {
            final int index = CellReference.convertColStringToIndex(name.substring(4));
            final LocalDate ldt = getLocalDate(index);
            return runningScript.getBuiltins().nullableDateTime(ldt == null ? null : ldt.atStartOfDay());
        }
        if (isColumnName(name)) {
            final int index = CellReference.convertColStringToIndex(name);
            return Janitor.nullableString(getString(index));
        }
        return JanitorObject.super.janitorGetAttribute(runningScript, name, required);
    }

    /**
     * Tells whether a name can be the name of an Excel column: one to three letters, as Excel's last column is XFD. Longer names
     * would make the column number overflow.
     *
     * @param name the name used in the script
     * @return true if the name is a column name
     */
    private static boolean isColumnName(final String name) {
        if (name == null || name.isEmpty() || name.length() > 3) {
            return false;
        }
        for (int i = 0; i < name.length(); i++) {
            final char c = name.charAt(i);
            if (!(c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z')) {
                return false;
            }
        }
        return true;
    }

    @Override
    default Dispatcher<FileRow> getDispatcher() {
        return DISPATCH;
    }

    @Override
    default @NotNull String janitorClassName() {
        return DISPATCH.getMetaData(Janitor.MetaData.CLASS);
    }
}
