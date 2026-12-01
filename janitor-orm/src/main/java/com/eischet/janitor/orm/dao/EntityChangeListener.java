// SPDX-FileCopyrightText: 2021-2026 Eischet Software e.K.
// SPDX-License-Identifier: MIT

package com.eischet.janitor.orm.dao;

import com.eischet.janitor.orm.entity.OrmObject;

/**
 * Notified when a DAO inserts, updates or deletes an entity.
 * @param <T> the type of the entities
 */
public interface EntityChangeListener<T extends OrmObject> {

    enum Type {
        INSERT,
        UPDATE,
        /**
         * Only some fields were written (see {@link Dao#partialUpdate}). The other fields of the entity may be out of date, so the
         * entity must not be taken as the state of the row.
         */
        PARTIAL_UPDATE,
        DELETE
    }

    /**
     * Called after an entity was inserted, updated or deleted.
     * @param type the kind of change
     * @param entity the entity
     */
    void onChange(Type type, T entity);

}
