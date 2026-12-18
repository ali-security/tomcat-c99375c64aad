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
package org.apache.catalina.connector;

import javax.servlet.ServletContext;

import org.junit.Assert;
import org.junit.Test;

import org.apache.catalina.Context;
import org.apache.tomcat.util.buf.UDecoder;
import org.easymock.EasyMock;

/**
 * Tests for {@link Request#getContextPath()}.
 */
public class TestRequestGetContextPath {

    @Test
    public void testGetContextPathRoot() {
        doTestGetContextPath("", "/foo/bar", "");
    }


    @Test
    public void testGetContextPathSimple() {
        doTestGetContextPath("/examples", "/examples/async/async0", "/examples");
    }


    @Test
    public void testGetContextPathNoServletPath() {
        doTestGetContextPath("/examples", "/examples", "/examples");
    }


    @Test
    public void testGetContextPathMultiSegment() {
        doTestGetContextPath("/a/b", "/a/b/c/d", "/a/b");
    }


    @Test
    public void testGetContextPathPathParameters() {
        doTestGetContextPath("/examples", "/examples;a=b/async/async0", "/examples;a=b");
    }


    @Test
    public void testGetContextPathEncoded() {
        doTestGetContextPath("/ex amples", "/ex%20amples/async/async0", "/ex%20amples");
    }


    @Test
    public void testGetContextPathMultipleSlashes() {
        doTestGetContextPath("/examples", "/examples//async/async0", "/examples");
    }


    /*
     * The context path is reached via a path that is normalized by the
     * container.
     */
    @Test
    public void testGetContextPathLeadingDotSegments() {
        doTestGetContextPath("/examples", "/a/b/../../examples/async/async0", "/a/b/../../examples");
    }


    /*
     * The first candidate that matches is followed by '..' so the context path
     * must be longer. If it isn't, the remainder of the URI is not within the
     * context.
     */
    @Test
    public void testGetContextPathDotSegmentsAfterContext() {
        doTestGetContextPath("/examples", "/examples/../examples/async/async0", "/examples/../examples");
    }


    @Test
    public void testGetContextPathDotSegmentsAfterContextRepeated() {
        doTestGetContextPath("/examples", "/examples/../examples/../examples/async/async0",
                "/examples/../examples/../examples");
    }


    @Test
    public void testGetContextPathEncodedDotSegmentsAfterContext() {
        doTestGetContextPath("/examples", "/examples/%2e%2e/examples/async/async0", "/examples/%2e%2e/examples");
        doTestGetContextPath("/examples", "/examples/.%2E/examples/async/async0", "/examples/.%2E/examples");
    }


    @Test
    public void testGetContextPathDotSegmentsWithPathParameterAfterContext() {
        doTestGetContextPath("/examples", "/examples/..;x=y/examples/async/async0", "/examples/..;x=y/examples");
    }


    @Test
    public void testGetContextPathMultiSegmentDotSegmentsAfterContext() {
        doTestGetContextPath("/a/b", "/a/b/../b/c/d", "/a/b/../b");
    }


    /*
     * The dot segments that climb out of the context do not immediately follow
     * the first match for the context path.
     */
    @Test
    public void testGetContextPathDotSegmentsLaterClimbOutOfContext() {
        doTestGetContextPath("/examples", "/examples/a/../../examples/async/async0", "/examples/a/../../examples");
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../../examples/async/async0",
                "/examples/a/b/c/../../../../examples");
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../../examples/a/../b",
                "/examples/a/b/c/../../../../examples");
    }


    /*
     * Enough dot segments to reach the context path but not to climb out of
     * the context.
     */
    @Test
    public void testGetContextPathDotSegmentsReturnToContext() {
        doTestGetContextPath("/examples", "/examples/a/b/c/../../..", "/examples");
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../d", "/examples");
    }


    /*
     * Dot segments that are within the servlet path / path info (do not climb
     * out of the context) are not part of the context path.
     */
    @Test
    public void testGetContextPathDotSegmentsWithinContext() {
        doTestGetContextPath("/examples", "/examples/foo/../bar", "/examples");
        doTestGetContextPath("/examples", "/examples/./bar", "/examples");
    }


    /*
     * If there is no longer candidate that matches, the first match is used
     * rather than failing.
     */
    @Test
    public void testGetContextPathDotSegmentsNoLongerMatch() {
        doTestGetContextPath("/examples", "/examples/../x", "/examples");
        doTestGetContextPath("/examples", "/examples/..", "/examples");
        // More dot segments than there are segments (the request would be
        // rejected before this point)
        doTestGetContextPath("/examples", "/examples/a/b/c/../../../../..", "/examples");
    }


    /*
     * Encoded solidus. By default (UDecoder.ALLOW_ENCODED_SLASH is not set)
     * the connector rejects a request URI that contains one so such requests
     * are rejected before this method would be called. It must not fail. The
     * tests for a connector that decodes encoded solidus are in
     * TestRequestGetContextPathAllowEncodedSlash as that setting is JVM wide.
     */
    @Test
    public void testGetContextPathEncodedSolidusReject() {
        Assert.assertFalse(UDecoder.ALLOW_ENCODED_SLASH);
        doTestGetContextPath("/test", "/test/a%2f..%2f..%2ftest/target", "/test");
    }


    @Test
    public void testGetContextPathEncodedSeparatorsNotDecoded() {
        // An encoded solidus is not a separator unless the connector decodes it
        Assert.assertFalse(UDecoder.ALLOW_ENCODED_SLASH);
        doTestGetContextPath("/test", "/test/x%2fy%5cz", "/test");
    }


    /*
     * Path parameters are removed before the URI is decoded so an encoded
     * solidus or reverse solidus within a path parameter is neither a
     * separator nor rejected.
     */
    @Test
    public void testGetContextPathEncodedSeparatorInPathParameter() {
        doTestGetContextPath("/test", "/test;v=%5cignored/target", "/test;v=%5cignored");
        doTestGetContextPath("/test", "/test;v=%2fignored/target", "/test;v=%2fignored");
        doTestGetContextPath("/test", "/test;a=%2f;b=%5c/target", "/test;a=%2f;b=%5c");
        doTestGetContextPath("/a/b", "/a;x=%2f/b;y=%5c/c", "/a;x=%2f/b;y=%5c");
    }


    @Test
    public void testGetContextPathPathParameterToEndOfUri() {
        doTestGetContextPath("/test", "/test;v=%2f", "/test;v=%2f");
    }


    @Test(timeout = 10000)
    public void testGetContextPathManySlashes() {
        StringBuilder slashes = new StringBuilder();
        for (int i = 0; i < 100000; i++) {
            slashes.append('/');
        }
        doTestGetContextPath("/a/b", "/a" + slashes + "b/c", "/a" + slashes + "b");
    }


    static void doTestGetContextPath(String canonicalContextPath, final String requestUri, String expected) {
        Connector connector = new Connector();
        final ServletContext servletContext = EasyMock.createMock(ServletContext.class);
        EasyMock.expect(servletContext.getContextPath()).andStubReturn(canonicalContextPath);
        final Context context = EasyMock.createMock(Context.class);
        EasyMock.expect(Boolean.valueOf(context.getAllowMultipleLeadingForwardSlashInPath())).andStubReturn(
                Boolean.FALSE);
        EasyMock.replay(servletContext, context);

        Request request = new Request(connector) {
            @Override
            public ServletContext getServletContext() {
                return servletContext;
            }

            @Override
            public Context getContext() {
                return context;
            }

            @Override
            public String getRequestURI() {
                return requestUri;
            }
        };
        request.getMappingData().contextSlashCount = (int) canonicalContextPath.chars().filter(c -> c == '/').count();

        Assert.assertEquals(requestUri, expected, request.getContextPath());
    }
}
