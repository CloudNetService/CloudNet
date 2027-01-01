/*
 * Copyright 2019-present CloudNetService team & contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.cloudnetservice.modules.bridge.config;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class BridgeConfigurationTest {

  @Test
  void testLegacyPrefix() {
    var config = configuration("Cloud | ", false);
    Assertions.assertEquals("Cloud | Welcome", message(config, "plain", true));
  }

  @Test
  void testExplicitPrefix() {
    var config = configuration("Cloud | ", false);
    Assertions.assertEquals("Cloud | Welcome", message(config, "explicit", true));
  }

  @Test
  void testPlaceholderMode() {
    var config = configuration("Cloud | ", true);
    Assertions.assertEquals("Welcome", message(config, "plain", true));
    Assertions.assertEquals("Cloud | Welcome", message(config, "explicit", true));
  }

  @Test
  void testDisabledPrefix() {
    for (var placeholderMode : List.of(false, true)) {
      var config = configuration("Cloud | ", placeholderMode);
      Assertions.assertEquals("Welcome", message(config, "plain", false));
      Assertions.assertEquals("Welcome", message(config, "explicit", false));
    }
  }

  @Test
  void testLocalizedMessage() {
    var config = configuration("Cloud | ", true);
    var message = config.findMessage(Locale.GERMANY, "explicit", Function.identity(), null, true);
    Assertions.assertEquals("Cloud | Willkommen", message);
  }

  @Test
  void testMissingMessage() {
    var config = configuration("Cloud | ", true);
    var message = config.findMessage(null, "missing", Function.identity(), "fallback", true);
    Assertions.assertEquals("fallback", message);
  }

  @Test
  void testEmptyPrefix() {
    var config = configuration("", true);
    Assertions.assertEquals("Welcome", message(config, "explicit", true));
  }

  private static BridgeConfiguration configuration(String prefix, boolean placeholderMode) {
    var messages = Map.of(
      "default", Map.of("plain", "Welcome", "explicit", "%prefix%Welcome"),
      "de", Map.of("explicit", "%prefix%Willkommen"));
    return new BridgeConfiguration(prefix, messages, List.of(), List.of(), List.of(), placeholderMode);
  }

  private static String message(BridgeConfiguration config, String key, boolean withPrefix) {
    return config.findMessage(null, key, Function.identity(), null, withPrefix);
  }
}
