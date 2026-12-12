package org.delcom.ifs25016springbootjournal.adapter.repository.jdbc;

import org.delcom.ifs25016springbootjournal.domain.exception.PersistenceException;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SchemaInitializerTest {

    @Test
    void statementsDropCommentsAndSplitOnSemicolon() {
        List<String> sql = SchemaInitializer.statements("-- komentar\nCREATE TABLE a (id INT);\n\n-- lagi\nCREATE TABLE b (id INT);\n;\n");
        assertEquals(List.of("CREATE TABLE a (id INT)", "CREATE TABLE b (id INT)"), sql);
    }

    @Test
    void initializeWrapsSqlFailure() {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:" + UUID.randomUUID() + ";INIT=RUNSCRIPT FROM 'tidak-ada.sql'");
        assertThrows(PersistenceException.class, () -> new SchemaInitializer(ds).initialize());
    }
}
