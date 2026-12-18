/*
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
package org.apache.coyote.ajp;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.channels.CompletionHandler;
import java.util.Arrays;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.junit.Assert;
import org.junit.Test;

import org.apache.coyote.AbstractProcessor;
import org.apache.tomcat.util.net.ApplicationBufferHandler;
import org.apache.tomcat.util.net.NioChannel;
import org.apache.tomcat.util.net.NioEndpoint;
import org.apache.tomcat.util.net.SSLSupport;
import org.apache.tomcat.util.net.SendfileDataBase;
import org.apache.tomcat.util.net.SendfileState;
import org.apache.tomcat.util.net.SocketBufferHandler;
import org.apache.tomcat.util.net.SocketWrapperBase;

/*
 * When a non-blocking write of a response body message could not be written
 * completely, the remainder of that message waits in the non-blocking write
 * buffer. The AJP control messages (flush, get body chunk and end response) are
 * written with blocking writes. Unless the non-blocking write buffer is emptied
 * first, a control message is written part way through the response body
 * message, corrupting the AJP stream between Tomcat and the reverse proxy.
 */
public class TestAjpProcessorNonBlockingWrite {

    private static final int SOCKET_WRITE_BUFFER_SIZE = 1024;
    private static final int BODY_SIZE = 3 * SOCKET_WRITE_BUFFER_SIZE;
    private static final byte BODY_BYTE = 'x';


    @Test
    public void testFlushMessageAfterPendingNonBlockingWrite() throws Exception {
        TesterSocketWrapper wrapper = new TesterSocketWrapper(new NioEndpoint());
        AjpProcessor processor = createProcessor(wrapper);

        byte[] body = writePendingNonBlocking(wrapper);

        processor.flush();

        validateOutput(body, wrapper.getOutput());
    }


    @Test
    public void testEndMessageAfterPendingNonBlockingWrite() throws Exception {
        TesterSocketWrapper wrapper = new TesterSocketWrapper(new NioEndpoint());
        AjpProcessor processor = createProcessor(wrapper);

        byte[] body = writePendingNonBlocking(wrapper);

        processor.finishResponse();

        validateOutput(body, wrapper.getOutput());
    }


    @Test
    public void testGetBodyChunkMessageAfterPendingNonBlockingWrite() throws Exception {
        TesterSocketWrapper wrapper = new TesterSocketWrapper(new NioEndpoint());
        AjpProcessor processor = createProcessor(wrapper);

        byte[] body = writePendingNonBlocking(wrapper);

        // No content length so the processor has to request the body
        Assert.assertFalse(processor.refillReadBuffer(false));

        validateOutput(body, wrapper.getOutput());
    }


    private static AjpProcessor createProcessor(SocketWrapperBase<?> wrapper) throws Exception {
        AjpNioProtocol protocol = new AjpNioProtocol();
        Assert.assertTrue(protocol.getAjpFlush());
        AjpProcessor processor = new AjpProcessor(protocol, null);

        Method setSocketWrapper =
                AbstractProcessor.class.getDeclaredMethod("setSocketWrapper", SocketWrapperBase.class);
        setSocketWrapper.setAccessible(true);
        setSocketWrapper.invoke(processor, wrapper);

        return processor;
    }


    /*
     * Simulate a response body message that is written with a non-blocking
     * write while the socket is not accepting any data. Part of the message is
     * held in the socket write buffer and the rest in the non-blocking write
     * buffer.
     */
    private static byte[] writePendingNonBlocking(TesterSocketWrapper wrapper) throws IOException {
        byte[] body = new byte[BODY_SIZE];
        Arrays.fill(body, BODY_BYTE);

        wrapper.write(false, body, 0, body.length);

        Assert.assertTrue(wrapper.hasDataToWrite());
        Assert.assertEquals(0, wrapper.getOutput().length);

        return body;
    }


    private static void validateOutput(byte[] body, byte[] output) {
        // The complete body must be written before the control message
        Assert.assertTrue("Control message not written", output.length > body.length);
        Assert.assertArrayEquals("Control message written part way through the body",
                body, Arrays.copyOf(output, body.length));
        // AJP messages from the container start with 'AB'
        Assert.assertEquals('A', output[body.length]);
        Assert.assertEquals('B', output[body.length + 1]);
        for (int i = body.length; i < output.length; i++) {
            Assert.assertNotEquals("Body data written after the control message",
                    BODY_BYTE, output[i]);
        }
    }


    private static class TesterSocketWrapper extends SocketWrapperBase<NioChannel> {

        private final ByteArrayOutputStream output = new ByteArrayOutputStream();

        TesterSocketWrapper(NioEndpoint endpoint) {
            super(null, endpoint);
            socketBufferHandler = new SocketBufferHandler(
                    SOCKET_WRITE_BUFFER_SIZE, SOCKET_WRITE_BUFFER_SIZE, false);
        }

        byte[] getOutput() {
            return output.toByteArray();
        }

        @Override
        protected void populateRemoteHost() {
            // NO-OP
        }

        @Override
        protected void populateRemoteAddr() {
            // NO-OP
        }

        @Override
        protected void populateRemotePort() {
            // NO-OP
        }

        @Override
        protected void populateLocalName() {
            // NO-OP
        }

        @Override
        protected void populateLocalAddr() {
            // NO-OP
        }

        @Override
        protected void populateLocalPort() {
            // NO-OP
        }

        @Override
        public int read(boolean block, byte[] b, int off, int len) throws IOException {
            return populateReadBuffer(b, off, len);
        }

        @Override
        public int read(boolean block, ByteBuffer to) throws IOException {
            return populateReadBuffer(to);
        }

        @Override
        public boolean isReadyForRead() throws IOException {
            return !socketBufferHandler.isReadBufferEmpty();
        }

        @Override
        public void setAppReadBufHandler(ApplicationBufferHandler handler) {
            // NO-OP
        }

        @Override
        protected void doClose() {
            // NO-OP
        }

        @Override
        protected void doWrite(boolean block, ByteBuffer from) throws IOException {
            if (block) {
                // Blocking writes always complete
                while (from.hasRemaining()) {
                    output.write(from.get());
                }
            }
            // Non-blocking writes: the socket is not accepting any data
        }

        @Override
        public void registerReadInterest() {
            // NO-OP
        }

        @Override
        public void registerWriteInterest() {
            // NO-OP
        }

        @Override
        public SendfileDataBase createSendfileData(String filename, long pos, long length) {
            return null;
        }

        @Override
        public SendfileState processSendfile(SendfileDataBase sendfileData) {
            return SendfileState.DONE;
        }

        @Override
        public void doClientAuth(SSLSupport sslSupport) throws IOException {
            // NO-OP
        }

        @Override
        public SSLSupport getSslSupport(String clientCertProvider) {
            return null;
        }

        @Override
        protected <A> OperationState<A> newOperationState(boolean read, ByteBuffer[] buffers,
                int offset, int length, BlockingMode block, long timeout, TimeUnit unit,
                A attachment, CompletionCheck check, CompletionHandler<Long, ? super A> handler,
                Semaphore semaphore, VectoredIOCompletionHandler<A> completion) {
            throw new UnsupportedOperationException();
        }
    }
}
