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
package org.apache.tomcat.util.http;

import org.junit.Assert;
import org.junit.Test;

public class TestRequestUtilNormalizeComplexity {

    @Test
    public void testNormalizeMixed01() {
        Assert.assertEquals("/a/c/", RequestUtil.normalize("//a//b/..//./c//"));
    }

    @Test
    public void testNormalizeMixed02() {
        Assert.assertEquals("/a", RequestUtil.normalize("/a/b/c/../.."));
    }

    @Test
    public void testNormalizeMixed03() {
        Assert.assertNull(RequestUtil.normalize("/a/./b/../../.."));
    }

    @Test
    public void testNormalizeMixed04() {
        Assert.assertEquals("/a/..b/.c", RequestUtil.normalize("/a/..b/./.c"));
    }

    @Test(timeout = 10000)
    public void testNormalizeManySlashes() {
        StringBuilder sb = new StringBuilder("/a");
        for (int i = 0; i < 500000; i++) {
            sb.append('/');
        }
        sb.append('b');
        Assert.assertEquals("/a/b", RequestUtil.normalize(sb.toString()));
    }

    @Test(timeout = 10000)
    public void testNormalizeManyDotSegments() {
        StringBuilder sb = new StringBuilder("/a");
        for (int i = 0; i < 200000; i++) {
            sb.append("/.");
        }
        for (int i = 0; i < 100000; i++) {
            sb.append("/b/..");
        }
        sb.append("/c");
        Assert.assertEquals("/a/c", RequestUtil.normalize(sb.toString()));
    }
}
