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

import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

import org.apache.tomcat.util.buf.UDecoder;

/**
 * Tests for {@link Request#getContextPath()} when the connector decodes
 * encoded solidus.
 */
public class TestRequestGetContextPathAllowEncodedSlash {

    @BeforeClass
    public static void setup() {
        // Read once when UDecoder is loaded so set it once for this class
        System.setProperty("org.apache.tomcat.util.buf.UDecoder.ALLOW_ENCODED_SLASH", "true");
        Assert.assertTrue(UDecoder.ALLOW_ENCODED_SLASH);
        System.setProperty("org.apache.catalina.connector.CoyoteAdapter.ALLOW_BACKSLASH", "true");
        Assert.assertTrue(CoyoteAdapter.ALLOW_BACKSLASH);
    }


    /*
     * Dot segments that return to the context path are handled in the same
     * way when encoded solidus are decoded.
     */
    @Test
    public void testGetContextPathDotSegmentsAfterContext() {
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/examples/../examples/async/async0",
                "/examples/../examples");
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/examples/a/b/c/../../../../examples/async/async0",
                "/examples/a/b/c/../../../../examples");
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/examples/../x", "/examples");
    }


    /*
     * The encoded solidus are separators so the remainder does leave the
     * context.
     */
    @Test
    public void testGetContextPathEncodedSolidusDecode() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test/a%2f..%2f..%2ftest/target",
                "/test/a%2f..%2f..%2ftest");
    }


    /*
     * The candidates for the context path must be decoded in the same way.
     * test%2fx is test/x so /test/../test%2fx/.. does return to /test.
     */
    @Test
    public void testGetContextPathEncodedSolidusDecodeCandidates() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test/../test%2fx/../test/target", "/test/../test");
    }


    /*
     * If the connector decodes encoded solidus they are path separators so the
     * context path may end at one.
     */
    @Test
    public void testGetContextPathContextPathEndsAtEncodedSolidus() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test%2fx/target", "/test");
    }


    @Test
    public void testGetContextPathContextPathContainsEncodedSolidus() {
        TestRequestGetContextPath.doTestGetContextPath("/a/b", "/a%2fb/target", "/a%2fb");
    }


    /*
     * Path parameters are removed before the URI is decoded so an encoded
     * solidus or reverse solidus within a path parameter is not a separator.
     */
    @Test
    public void testGetContextPathEncodedSeparatorInPathParameter() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test;v=%5cignored/target", "/test;v=%5cignored");
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test;v=%2fignored/target", "/test;v=%2fignored");
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test;a=%2f;b=%5c/target", "/test;a=%2f;b=%5c");
        TestRequestGetContextPath.doTestGetContextPath("/a/b", "/a;x=%2f/b;y=%5c/c", "/a;x=%2f/b;y=%5c");
    }


    @Test
    public void testGetContextPathEncodedSeparatorInPathParameterAfterContext() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test/target;v=%2fx", "/test");
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test/..;v=%2f/test/target", "/test/..;v=%2f/test");
    }


    @Test
    public void testGetContextPathPathParameterToEndOfUri() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test;v=%2f", "/test;v=%2f");
    }


    @Test
    public void testGetContextPathEncodedReverseSolidus() {
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/x%5c..%5cexamples%5casync",
                "/x%5c..%5cexamples");
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/examples%5casync", "/examples");
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/examples%5C..%5Cexamples%5Casync",
                "/examples%5C..%5Cexamples");
        TestRequestGetContextPath.doTestGetContextPath("/a/b", "/a%5cb/c", "/a%5cb");
    }


    @Test
    public void testGetContextPathReverseSolidus() {
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/x\\..\\examples\\async", "/x\\..\\examples");
        TestRequestGetContextPath.doTestGetContextPath("/examples", "/examples\\async", "/examples");
    }


    @Test
    public void testGetContextPathEncodedReverseSolidusInPathParameter() {
        TestRequestGetContextPath.doTestGetContextPath("/test", "/test;v=%5cignored/target", "/test;v=%5cignored");
    }
}
