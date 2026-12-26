package com.study.dbgateway.security;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SqlGuardTest {

    private final SqlGuard guard = new SqlGuard();

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT 1",
            "select id, name from user where id = 1",
            "SELECT * FROM `order` o JOIN user u ON o.user_id = u.id WHERE u.name LIKE '%a%' LIMIT 10",
            "SELECT * FROM t WHERE id IN (SELECT id FROM t2)",
            "SELECT a FROM t1 UNION ALL SELECT a FROM t2",
            "WITH x AS (SELECT 1 AS a) SELECT * FROM x",
            "SELECT /*+ MAX_EXECUTION_TIME(1000) */ * FROM t",
            "SELECT 1;",
            "SHOW TABLES",
            "SHOW CREATE TABLE t",
            "show create table `db`.`order`;",
            "SHOW INDEX FROM t",
            "SHOW COLUMNS FROM t",
            "DESC t",
            "DESCRIBE t",
            "EXPLAIN SELECT * FROM t WHERE id = 1"
    })
    void queryAllowed(String sql) {
        assertDoesNotThrow(() -> guard.checkQuery(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "SELECT 1; DROP TABLE t",
            "SELECT 1; SELECT 2",
            "DROP TABLE t",
            "TRUNCATE TABLE t",
            "ALTER TABLE t ADD COLUMN a INT",
            "CREATE TABLE t (id INT)",
            "RENAME TABLE a TO b",
            "INSERT INTO t VALUES (1)",
            "UPDATE t SET a = 1 WHERE id = 1",
            "DELETE FROM t WHERE id = 1",
            "GRANT ALL ON *.* TO 'u'@'%'",
            "SET autocommit = 0",
            "CALL some_proc()",
            "USE other_db",
            "LOAD DATA INFILE '/tmp/a.csv' INTO TABLE t",
            "SELECT * FROM t INTO OUTFILE '/tmp/a.txt'",
            "SELECT * INTO new_table FROM t",
            "SELECT * FROM t WHERE id = 1 FOR UPDATE",
            "SELECT * FROM t WHERE id = 1 LOCK IN SHARE MODE",
            "SELECT * FROM t FOR SHARE",
            "SELECT LOAD_FILE('/etc/passwd')",
            "SELECT 1 /*! INTO OUTFILE '/tmp/a.txt' */",
            "SELECT 1 /*!50000 , SLEEP(1) */",
            "EXPLAIN ANALYZE SELECT * FROM t",
            "SHOW CREATE TABLE t; DROP TABLE t",
            "SHOW CREATE USER root",
            "这不是SQL"
    })
    void queryRejected(String sql) {
        assertThrows(SqlRejectedException.class, () -> guard.checkQuery(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "INSERT INTO t (a, b) VALUES (1, 'x')",
            "INSERT INTO t (a) SELECT a FROM t2 WHERE id > 1",
            "INSERT INTO t (id, a) VALUES (1, 2) ON DUPLICATE KEY UPDATE a = 2",
            "UPDATE t SET a = 1 WHERE id = 1",
            "UPDATE t1 JOIN t2 ON t1.id = t2.id SET t1.a = t2.a WHERE t2.b = 1",
            "DELETE FROM t WHERE id = 1"
    })
    void updateAllowed(String sql) {
        assertDoesNotThrow(() -> guard.checkUpdate(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "UPDATE t SET a = 1",
            "DELETE FROM t",
            "UPDATE t SET a = 1 /*!99999 WHERE id = 1 */",
            "DELETE FROM t WHERE id = 1; DROP TABLE t",
            "SELECT * FROM t",
            "DROP TABLE t",
            "TRUNCATE TABLE t",
            "ALTER TABLE t DROP COLUMN a",
            "CREATE TABLE t (id INT)",
            "GRANT ALL ON *.* TO 'u'@'%'"
    })
    void updateRejected(String sql) {
        assertThrows(SqlRejectedException.class, () -> guard.checkUpdate(sql));
    }
}
