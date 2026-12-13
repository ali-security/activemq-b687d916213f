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

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Helper methods used to validate the keys and service paths that are looked
 * up through a {@link FactoryFinder} so that a key can not be used to load a
 * service definition from outside of the directory the finder is configured with.
 */
public final class FactoryFinderSupport {

    private FactoryFinderSupport() {
    }

    /**
     * Validates that the given key may be appended to the given FactoryFinder
     * base path without escaping it.
     *
     * @param path the base path the FactoryFinder searches for implementations
     * @param key the key that is appended to the base path
     * @throws InstantiationException if the key contains path separators or
     *         escapes the configured directory
     */
    public static void validateKey(final String path, final String key) throws InstantiationException {
        // Validate the key has no path separators
        if (containsPathSeparators(key)) {
            throw new InstantiationException("Provided key may not contain path separators");
        }

        // Normalize the base path with the given key. This
        // will resolve/remove any relative ".." sections of the path.
        // Example: "/dir1/dir2/dir3/../file" becomes "/dir1/dir2/file"
        final Path basePath = Paths.get(path);
        final Path resolvedPath = basePath.resolve(key).normalize();

        // Validate the resolved path is still within the original defined
        // root path and throw an error of it is not.
        if (!resolvedPath.startsWith(basePath)) {
            throw new InstantiationException("Provided key escapes the FactoryFinder configured directory");
        }
    }

    /**
     * Validates a full service path (a FactoryFinder base path with the key
     * already appended) as handed to a {@link FactoryFinder.ObjectFactory}.
     *
     * @param path the full service path
     * @throws InstantiationException if the path contains backslashes or
     *         relative ".." sections that escape the configured directory
     */
    public static void validateServicePath(final String path) throws InstantiationException {
        if (path.indexOf('\\') >= 0) {
            throw new InstantiationException("Provided key may not contain path separators");
        }
        for (String segment : path.split("/")) {
            if ("..".equals(segment)) {
                throw new InstantiationException("Provided key escapes the FactoryFinder configured directory");
            }
        }
    }

    public static boolean containsPathSeparators(String str) {
        // Check for forward and backslash
        return str.contains("/") || str.contains("\\");
    }
}
