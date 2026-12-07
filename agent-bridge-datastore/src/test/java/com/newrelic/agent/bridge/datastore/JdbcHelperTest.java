/*
 *
 *  * Copyright 2020 New Relic Corporation. All rights reserved.
 *  * SPDX-License-Identifier: Apache-2.0
 *
 */

package com.newrelic.agent.bridge.datastore;

import com.newrelic.agent.bridge.Agent;
import com.newrelic.agent.bridge.AgentBridge;
import org.junit.Assert;
import org.junit.Test;
import com.newrelic.api.agent.NewRelic;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.Driver;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;

public class JdbcHelperTest {

    @Test
    public void testParseInstanceIdentifier() {
        // derby
        assertEquals("myDB", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:myDB"));
        assertEquals("d1b", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:memory:d1b"));
        assertEquals("C:\\myderby\\db", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:memory:C:\\myderby\\db"));
        assertEquals("/home/myname/db", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:memory:/home/myname/db"));
        assertEquals("/home/myname/../myname/db", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:memory:/home/myname/../myname/db"));
        assertEquals("~/sample", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:file:~/sample?username=user;password=passwd"));
        assertEquals("/var/db/sample", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:directory:/var/db/sample"));
        assertEquals("../otherDirectory/myDB", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:../otherDirectory/myDB"));
        assertEquals("C:/sample", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:file:C:/sample;password=passwd"));

        // h2
        assertEquals("mydbname", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:mem:mydbname?username=MyUsername&password=ThisisSecret"));
        assertEquals("C:/data", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:C:/data"));
        assertEquals("~/TEST1234", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:file:~/TEST1234?password=s3kr3t"));
        assertEquals("~/test", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:~/test;USERNAME=user,PASSWORD=s3kr3t"));
        assertEquals("/data/sample", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:file:/data/sample"));
        assertEquals("C:/data/sample", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:file:C:/data/sample"));
        assertEquals("<databaseName>", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:mem:<databaseName>"));
        assertEquals("mydbname", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:mem:mydbname"));
        assertEquals("play", JdbcHelper.parseInMemoryIdentifier("jdbc:h2:mem:play;MODE=MYSQL"));

        // hsqldb
        assertEquals("/opt/db/testdb", JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:file:/opt/db/testdb, "));
        assertEquals("mymemdb", JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:mem:mymemdb, SA, "));
        assertEquals("org.my.path.resdb", JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:res:org.my.path.resdb"));
        assertEquals("mymemdb", JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:mymemdb"));
        assertEquals("/opt/db/testdb", JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:file:/opt/db/testdb;ifexists=true, SA"));
        assertEquals("sample", JdbcHelper.parseInMemoryIdentifier("jdbc:derby:sample"));
        assertEquals("/opt/db/testdb", JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:/opt/db/testdb;shutdown=true"));

        // sqlite
        assertEquals("C:/work/mydatabase.db", JdbcHelper.parseInMemoryIdentifier("jdbc:sqlite:C:/work/mydatabase.db"));
        assertEquals("/home/rms/work/my.db", JdbcHelper.parseInMemoryIdentifier("jdbc:sqlite:/home/rms/work/my.db"));
        assertEquals("sample.db", JdbcHelper.parseInMemoryIdentifier("jdbc:sqlite:sample.db"));
        assertEquals("memory", JdbcHelper.parseInMemoryIdentifier("jdbc:sqlite::memory:"));
    }

    @Test
    public void testParseFailsJdbcTCPConnections() {
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:sqlserver://win-doze-database.xdp.nerd.us:1433;authenticationScheme=nativeAuthentication;xopenStates=false;sendTimeAsDatetime=true;trustServerCertificate=false;sendStringParametersAsUnicode=true;selectMethod=direct;responseBuffering=adaptive;packetSize=8000;mu ltiSubnetFailover=false;loginTimeout=15;lockTimeout=-1;lastUpdateCount=true;encrypt=false;disableStatementPooling=true;databaseName=javaagent;applicationName=Microsoft JDBC Driver for SQL Server;applicationIntent=readwrite;"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:sqlserver://win-doze-database.xdp.nerd.us"));

        // MySQL
        // https://dev.mysql.com/doc/connector-j/5.1/en/connector-j-reference-configuration-properties.html
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql:/sakila"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql://mycoolhost.net:3306/select?wat=true"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql://mycoolhost.net/select"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql:loadbalance://localhost:3306,localhost:3310/sakila"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql:replication://master,slave1,slave2,slave3/test"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql://address=(protocol=tcp)(host=localhost)(port=3306)/db"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mysql://address=(protocol=pipe)(path=\\\\.\\pipe\\MySQL57)/test"));

        // Postgres
        // https://jdbc.postgresql.org/documentation/80/connect.html
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:postgresql:agent_t?loadBalanceHosts=true\""));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:postgresql:database"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:postgresql://host/database"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:postgresql://host:1234/database"));

        // informix
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:informix-\n"
                + "sqli://123.45.67.89:1533/testDB:INFORMIXSERVER=myserver;user=rdtest;password-\n"
                + "test"));

        // MariaDB
        // https://mariadb.com/kb/en/mariadb/about-mariadb-connector-j/
        //
        // jdbc:(mysql|mariadb):[replication:|failover:|sequential:|aurora:]//<hostDescription>[,<hostDescription>...]/[database][?<key1>=<value1>[&<key2>=<value2>]]
        // host description
        // <host>[:<portnumber>]  or address=(host=<host>)[(port=<portnumber>)][(type=(master|slave))]
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mariadb://myhost/db"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mariadb://myhost:1234/db"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mariadb:replication://myhost:1234/db"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:mariadb//address=(host=127.0.0.1)"));

        // Oracle
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:oracle:thin:@199.26.328.251:49161/xe"));

        // DB2
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:weblogic:db2://server1:50000;DatabaseName=jdbc;Database=acct;"));

        // Hsqldb
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb:hsql://localhost/xdb, SA"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:hsqldb://localhost/xdb, SA"));

        // Derby
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:derby://localhost:1527/DerbyDB"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:derby://myhost:1527/memory:myDB;create=true"));

        // h2
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:h2://localhost:1527/H2DB"));
        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.parseInMemoryIdentifier("jdbc:h2://1928.168.1.1:1527/H2DB;password=s3kr3t"));
    }

    @Test
    public void testCacheConnectionURL() throws SQLException {
        final Connection connection = Mockito.mock(Connection.class);
        final DatabaseMetaData metaData = Mockito.mock(DatabaseMetaData.class);
        Mockito.when(connection.getMetaData()).thenReturn(metaData);

        // First call succeeds, subsequent calls throw an exception
        Mockito.when(metaData.getURL())
               .thenReturn("connectionString")
               .thenThrow(new RuntimeException("bang! I should only be called once"));

        Assert.assertEquals("connectionString", JdbcHelper.getConnectionURL(connection));
        Assert.assertEquals("connectionString", JdbcHelper.getConnectionURL(connection));
        Assert.assertEquals("connectionString", JdbcHelper.getConnectionURL(connection));
    }

    @Test
    public void putAndGetConnectionFactory_withValidFactory_isSuccessful() throws SQLException {
        final Connection connection = Mockito.mock(Connection.class);
        final DatabaseMetaData metaData = Mockito.mock(DatabaseMetaData.class);
        Mockito.when(connection.getMetaData()).thenReturn(metaData);
        Mockito.when(metaData.getURL()).thenReturn("connUrl1");
        final ConnectionFactory factory = Mockito.mock(ConnectionFactory.class);

        assertNull(JdbcHelper.getConnectionFactory(connection));
        assertFalse(JdbcHelper.connectionFactoryExists(connection));
        JdbcHelper.putConnectionFactory("connUrl1", factory);
        assertEquals(factory, JdbcHelper.getConnectionFactory(connection));
        assertTrue(JdbcHelper.connectionFactoryExists(connection));
    }

    @Test
    public void putAndGetDatabaseName_withValidName_isSuccessful() throws SQLException {
        final Connection connection = Mockito.mock(Connection.class);
        final DatabaseMetaData metaData = Mockito.mock(DatabaseMetaData.class);
        Mockito.when(connection.getMetaData()).thenReturn(metaData);
        Mockito.when(metaData.getURL()).thenReturn("connUrl3");
        final ConnectionFactory factory = Mockito.mock(ConnectionFactory.class);

        assertNull(JdbcHelper.getCachedDatabaseName(connection));
        assertFalse(JdbcHelper.databaseNameExists(connection));
        JdbcHelper.putDatabaseName("connUrl3", "dbName1");
        assertEquals("dbName1", JdbcHelper.getCachedDatabaseName(connection));
        assertTrue(JdbcHelper.databaseNameExists(connection));
    }

    @Test
    public void putAndGetVendor_withValidName_isSucccessful() {
        DatabaseVendor vendor = Mockito.mock(JdbcDatabaseVendor.class);
        Mockito.when(vendor.getType()).thenReturn("test");
        Assert.assertEquals(UnknownDatabaseVendor.INSTANCE, JdbcHelper.getVendor(Driver.class, "jdbc:test"));
        JdbcHelper.putVendor(Driver.class, vendor);
        assertEquals(vendor, JdbcHelper.getVendor(Driver.class, "jdbc:test"));

        // also test to make sure we can get it by the url without a valid class
        assertEquals(vendor, JdbcHelper.getVendor(JdbcHelperTest.class, "jdbc:test"));
    }

    @Test
    public void getDatabaseName_allCases() throws SQLException {
        final Connection connection = Mockito.mock(Connection.class);
        Mockito.when(connection.getCatalog()).thenReturn("myCatalog");

        assertEquals(JdbcHelper.UNKNOWN, JdbcHelper.getDatabaseName(null));
        assertEquals("myCatalog", JdbcHelper.getDatabaseName(connection));
    }

    @Test
    public void testAddSqlMetadataCommentIfNeeded_withVariousConfigs() throws Exception {
        // Null SQL - should return null
        assertNull(JdbcHelper.addSqlMetadataCommentIfNeeded(null));

        // Empty SQL - empty String
        assertEquals("", JdbcHelper.addSqlMetadataCommentIfNeeded(""));

        Agent originalAgent = AgentBridge.agent;
        Agent mockAgent = Mockito.mock(Agent.class, Answers.RETURNS_DEEP_STUBS);

        try (MockedStatic<NewRelic> nRMockedStatic = mockStatic(NewRelic.class, Answers.RETURNS_DEEP_STUBS)) {
            nRMockedStatic.when(() -> NewRelic.getAgent().getConfig().getValue("transaction_tracer.sql_metadata_comments.enabled", false))
                    .thenReturn(Boolean.TRUE);

            AgentBridge.agent = mockAgent;
            Mockito.when(mockAgent.getEntityGuid(false)).thenReturn("abc123");

            JdbcHelper.invalidateMetadataCommentConfig();
            JdbcHelper.resetEntityGuidCache();

            // Escaped JDBC call syntax should not have the comment added
            String escapedCall = "{ exec proc() }";
            assertEquals(escapedCall, JdbcHelper.addSqlMetadataCommentIfNeeded(escapedCall));

            String escapedCallNoSpace = "{call proc()}";
            assertEquals(escapedCallNoSpace, JdbcHelper.addSqlMetadataCommentIfNeeded(escapedCallNoSpace));

            // A normal SQL statement should still get the metadata comment prepended
            String sql = "select * from foo";
            String result = JdbcHelper.addSqlMetadataCommentIfNeeded(sql);
            assertTrue(result.startsWith("/*" + JdbcHelper.SQL_METADATA_COMMENTS_SVC_GUID + "=\"abc123\"*/"));
            assertTrue(result.endsWith(sql));
        } finally {
            AgentBridge.agent = originalAgent;
            JdbcHelper.invalidateMetadataCommentConfig();
            JdbcHelper.resetEntityGuidCache();
        }
    }

    @Test
    public void testEntityGuidCaching_retriesOnEmptyString() {
        // Save the original agent to restore it later
        Agent originalAgent = AgentBridge.agent;
        Agent mockAgent = Mockito.mock(Agent.class);

        try {
            JdbcHelper.resetEntityGuidCache();

            // Empty string on first call
            Mockito.when(mockAgent.getEntityGuid(false)).thenReturn("");
            AgentBridge.agent = mockAgent;
            String result1 = JdbcHelper.getEntityGuid();
            assertEquals("", result1);
            Mockito.verify(mockAgent, Mockito.times(1)).getEntityGuid(false);

            // Should retry the fetch on the second call
            String result2 = JdbcHelper.getEntityGuid();
            assertEquals("", result2);
            Mockito.verify(mockAgent, Mockito.times(2)).getEntityGuid(false);

            // 3rd time - return a valid value and cache it
            Mockito.when(mockAgent.getEntityGuid(false)).thenReturn("12345");
            String result3 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result3);
            Mockito.verify(mockAgent, Mockito.times(3)).getEntityGuid(false);

            // 4th time - return cached value (getEntityGuid should not be called again)
            String result4 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result4);
            Mockito.verify(mockAgent, Mockito.times(3)).getEntityGuid(false);

        } finally {
            // Restore original agent and reset cache
            AgentBridge.agent = originalAgent;
            JdbcHelper.resetEntityGuidCache();
        }
    }

    @Test
    public void testEntityGuidCaching_cachesNonEmptyValue() {
        Agent originalAgent = AgentBridge.agent;
        Agent mockAgent = Mockito.mock(Agent.class);

        try {
            JdbcHelper.resetEntityGuidCache();

            // Agent immediately returns a valid GUID (already connected)
            Mockito.when(mockAgent.getEntityGuid(false))
                   .thenReturn("12345")
                   .thenThrow(new RuntimeException("yo, this should only be called one time"));
            AgentBridge.agent = mockAgent;

            // Call 3 times, the getEntityGuid method should only be executed once
            String result1 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result1);

            String result2 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result2);

            String result3 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result3);

            Mockito.verify(mockAgent, Mockito.times(1)).getEntityGuid(false);

        } finally {
            AgentBridge.agent = originalAgent;
            JdbcHelper.resetEntityGuidCache();
        }
    }

    @Test
    public void testEntityGuidCaching_handlesNull() {
        Agent originalAgent = AgentBridge.agent;
        Agent mockAgent = Mockito.mock(Agent.class);

        try {
            JdbcHelper.resetEntityGuidCache();

            // Same type of test as when an empty string is returned
            Mockito.when(mockAgent.getEntityGuid(false)).thenReturn(null);
            AgentBridge.agent = mockAgent;

            // null on first call
            String result1 = JdbcHelper.getEntityGuid();
            assertNull(result1);
            Mockito.verify(mockAgent, Mockito.times(1)).getEntityGuid(false);

            // retry on second call
            String result2 = JdbcHelper.getEntityGuid();
            assertNull(result2);
            Mockito.verify(mockAgent, Mockito.times(2)).getEntityGuid(false);

            // Valid value on call 3
            Mockito.when(mockAgent.getEntityGuid(false)).thenReturn("12345");
            String result3 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result3);
            Mockito.verify(mockAgent, Mockito.times(3)).getEntityGuid(false);

            // Return cached value on 4th call, getEntityGuid should not be called again
            String result4 = JdbcHelper.getEntityGuid();
            assertEquals("12345", result3);
            Mockito.verify(mockAgent, Mockito.times(3)).getEntityGuid(false);

        } finally {
            AgentBridge.agent = originalAgent;
            JdbcHelper.resetEntityGuidCache();
        }
    }

    @Test
    public void testInitStatementCachesReturnsDefaultCacheType() {
        Class<?> expectedDefaultCacheType = AgentBridge.collectionFactory.createConcurrentWeakKeyedMap().getClass();
        Class<?> actualDefaultCacheType = JdbcHelper.initStatementCache("test_cache").getClass();
        assertEquals("Default statement cache type should be a weak keyed cache", expectedDefaultCacheType, actualDefaultCacheType);
    }

    @Test
    public void testInitStatementCacheWeakKeysDisabledReturnsVanillaCHM() {
        try (MockedStatic<NewRelic> nRMockedStatic = mockStatic(NewRelic.class, Answers.RETURNS_DEEP_STUBS)) {
            addDefaultConfigValToAgentMock(nRMockedStatic);
            nRMockedStatic.when(() -> NewRelic.getAgent().getConfig().getValue(
                    eq("jdbc_statement_weak_key_caching.enabled"), any(Boolean.class)))
                    .thenReturn(false);

            Map<Statement, String> cache = JdbcHelper.initStatementCache("test_cache_disabled");

            Class<?> expectedCacheType = AgentBridge.collectionFactory.createVanillaJavaConcurrentHashMap(1024).getClass();
            assertEquals("When weak key caching is disabled, should return a ConcurrentHashMap",
                    expectedCacheType, cache.getClass());
        }
    }

    @Test
    public void testInitStatementCacheWeakKeysEnabledReturnsDefaultCacheType() {
        try (MockedStatic<NewRelic> nRMockedStatic = mockStatic(NewRelic.class, Answers.RETURNS_DEEP_STUBS)) {
            addDefaultConfigValToAgentMock(nRMockedStatic);
            nRMockedStatic.when(() -> NewRelic.getAgent().getConfig().getValue(
                    eq("jdbc_statement_weak_key_caching.enabled"), any(Boolean.class)))
                    .thenReturn(true);

            Map<Statement, String> cache = JdbcHelper.initStatementCache("test_cache_enabled");

            Class<?> expectedCacheType = AgentBridge.collectionFactory.createConcurrentWeakKeyedMap().getClass();
            assertEquals("When weak key caching is enabled, should return a weak keyed cache",
                    expectedCacheType, cache.getClass());
        }
    }

    @Test
    public void testRemoveStatementClearsBothCaches() throws SQLException {
        Statement st = Mockito.mock(Statement.class);
        String fakeSql = "SELECT * FROM foo";
        Object[] fakeParams = {"bar", 6};

        //Add the st to both caches and make sure it's in there.
        JdbcHelper.putSql(st, fakeSql);
        JdbcHelper.putParams(st, fakeParams);
        assertEquals(fakeSql, JdbcHelper.getSql(st));
        assertEquals(fakeParams, JdbcHelper.getParams(st));

        //Remove should remove from both caches.
        JdbcHelper.removeStatement(st);
        assertNull(JdbcHelper.getSql(st));
        assertNull(JdbcHelper.getParams(st));
    }

    //This config setting is read by JdbcHelper when it is initialized, so it needs to be added to the static mock.
    private void addDefaultConfigValToAgentMock(MockedStatic<NewRelic> nRMockedStatic){
        nRMockedStatic.when(() -> NewRelic.getAgent().getConfig().getValue(
                eq("jdbc_helper_cache_expire_time"), any()))
                .thenReturn(7200);
    }
}