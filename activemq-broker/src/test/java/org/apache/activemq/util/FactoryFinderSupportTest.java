/**
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.apache.activemq.util;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.net.URI;

import javax.net.ServerSocketFactory;

import org.apache.activemq.broker.BrokerFactory;
import org.apache.activemq.broker.BrokerFactoryHandler;
import org.apache.activemq.broker.DefaultBrokerFactory;
import org.apache.activemq.broker.region.group.GroupFactoryFinder;
import org.apache.activemq.broker.region.group.MessageGroupMapFactory;
import org.apache.activemq.broker.region.group.SimpleMessageGroupMapFactory;
import org.apache.activemq.openwire.OpenWireFormatFactory;
import org.apache.activemq.transport.TransportFactory;
import org.apache.activemq.transport.auto.AutoTcpTransportServer;
import org.apache.activemq.transport.tcp.TcpTransportFactory;
import org.apache.activemq.wireformat.WireFormatFactory;
import org.junit.Test;

public class FactoryFinderSupportTest {

    private static final String TRANSPORT_FACTORY_PATH = "META-INF/services/org/apache/activemq/transport/";

    private static final String SEPARATORS_MESSAGE = "Provided key may not contain path separators";
    private static final String ESCAPES_MESSAGE = "Provided key escapes the FactoryFinder configured directory";

    // Test path traversal attempts will throw an error
    @Test
    public void testPathTraversal() throws Exception {
        try {
            FactoryFinderSupport.validateKey(TRANSPORT_FACTORY_PATH, "../../tcp");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals(SEPARATORS_MESSAGE, e.getMessage());
        }
    }

    // Test path traversal attempts will throw an error
    @Test
    public void testPathTraversal2() throws Exception {
        try {
            FactoryFinderSupport.validateKey(TRANSPORT_FACTORY_PATH, "..");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals(ESCAPES_MESSAGE, e.getMessage());
        }
    }

    @Test
    public void testPathTraversal3() throws Exception {
        // test backslashes as well
        try {
            FactoryFinderSupport.validateKey(TRANSPORT_FACTORY_PATH, "..\\..\\tcp");
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals(SEPARATORS_MESSAGE, e.getMessage());
        }
    }

    @Test
    public void testValidKey() throws Exception {
        FactoryFinderSupport.validateKey(TRANSPORT_FACTORY_PATH, "tcp");
        FactoryFinderSupport.validateKey(TRANSPORT_FACTORY_PATH, "nio+ssl");
    }

    @Test
    public void testContainsPathSeparators() {
        assertTrue(FactoryFinderSupport.containsPathSeparators("../tcp"));
        assertTrue(FactoryFinderSupport.containsPathSeparators("..\\tcp"));
        assertFalse(FactoryFinderSupport.containsPathSeparators("tcp"));
        assertFalse(FactoryFinderSupport.containsPathSeparators(".."));
    }

    @Test
    public void testServicePath() throws Exception {
        FactoryFinderSupport.validateServicePath(TRANSPORT_FACTORY_PATH + "tcp");

        assertServicePathRejected(TRANSPORT_FACTORY_PATH + "../../tcp", ESCAPES_MESSAGE);
        assertServicePathRejected(TRANSPORT_FACTORY_PATH + "..", ESCAPES_MESSAGE);
        assertServicePathRejected(TRANSPORT_FACTORY_PATH + "..\\..\\tcp", SEPARATORS_MESSAGE);
    }

    @Test
    public void testBrokerFactoryPathTraversal() throws Exception {
        // a broker factory handler from the expected directory still loads
        BrokerFactoryHandler handler = BrokerFactory.createBrokerFactoryHandler("broker");
        assertTrue(handler instanceof DefaultBrokerFactory);

        // escape the broker directory to instantiate a message group factory
        assertCause(brokerFactoryFailure("../groups/simple"), SEPARATORS_MESSAGE);
        assertCause(brokerFactoryFailure("..\\groups\\simple"), SEPARATORS_MESSAGE);
        assertCause(brokerFactoryFailure(".."), ESCAPES_MESSAGE);
    }

    @Test
    public void testGroupFactoryFinderPathTraversal() throws Exception {
        // message group factories from the expected directory still load
        MessageGroupMapFactory factory = GroupFactoryFinder.createMessageGroupMapFactory("simple");
        assertTrue(factory instanceof SimpleMessageGroupMapFactory);
        assertNotNull(GroupFactoryFinder.createMessageGroupMapFactory("cached?cacheSize=10"));

        // escape the groups directory to instantiate a broker factory
        assertCause(groupFactoryFailure("../broker/broker"), SEPARATORS_MESSAGE);
        assertCause(groupFactoryFailure("../groups/simple?cacheSize=10"), SEPARATORS_MESSAGE);
        assertCause(groupFactoryFailure("..\\broker\\broker"), SEPARATORS_MESSAGE);
        assertCause(groupFactoryFailure(".."), ESCAPES_MESSAGE);
    }

    @Test
    public void testAutoTransportPathTraversal() throws Exception {
        AutoTcpTransportServer server = new AutoTcpTransportServer(new TcpTransportFactory(),
                new URI("auto://localhost:0"), ServerSocketFactory.getDefault(), null, null);

        // wire formats and transports from the expected directories still load
        WireFormatFactory wireFormatFactory = server.findWireFormatFactory("default", null);
        assertTrue(wireFormatFactory instanceof OpenWireFormatFactory);
        TransportFactory transportFactory = server.findTransportFactory("tcp", null);
        assertTrue(transportFactory instanceof TcpTransportFactory);

        // escape the wireformat directory to instantiate a transport factory
        try {
            server.findWireFormatFactory("../transport/tcp", null);
            fail("should have failed instantiation");
        } catch (IOException e) {
            assertCause(e, SEPARATORS_MESSAGE);
        }
        try {
            server.findWireFormatFactory("..", null);
            fail("should have failed instantiation");
        } catch (IOException e) {
            assertCause(e, ESCAPES_MESSAGE);
        }

        // escape the transport directory to instantiate a wire format factory
        try {
            server.findTransportFactory("../wireformat/default", null);
            fail("should have failed instantiation");
        } catch (IOException e) {
            assertCause(e, SEPARATORS_MESSAGE);
        }
        try {
            server.findTransportFactory("..\\wireformat\\default", null);
            fail("should have failed instantiation");
        } catch (IOException e) {
            assertCause(e, SEPARATORS_MESSAGE);
        }
        try {
            server.findTransportFactory("..", null);
            fail("should have failed instantiation");
        } catch (IOException e) {
            assertCause(e, ESCAPES_MESSAGE);
        }
    }

    private static void assertServicePathRejected(String path, String message) {
        try {
            FactoryFinderSupport.validateServicePath(path);
            fail("should have failed instantiation");
        } catch (InstantiationException e) {
            assertEquals(message, e.getMessage());
        }
    }

    private static IOException brokerFactoryFailure(String type) {
        try {
            BrokerFactory.createBrokerFactoryHandler(type);
        } catch (IOException e) {
            return e;
        }
        throw new AssertionError("should have failed instantiation of " + type);
    }

    private static IOException groupFactoryFailure(String type) {
        try {
            GroupFactoryFinder.createMessageGroupMapFactory(type);
        } catch (IOException e) {
            return e;
        }
        throw new AssertionError("should have failed instantiation of " + type);
    }

    private static void assertCause(IOException e, String message) {
        Throwable cause = e.getCause();
        assertTrue("unexpected cause: " + cause, cause instanceof InstantiationException);
        assertEquals(message, cause.getMessage());
    }
}
