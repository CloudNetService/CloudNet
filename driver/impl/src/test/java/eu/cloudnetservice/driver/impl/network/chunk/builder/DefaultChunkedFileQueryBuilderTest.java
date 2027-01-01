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

package eu.cloudnetservice.driver.impl.network.chunk.builder;

import eu.cloudnetservice.driver.ComponentInfo;
import eu.cloudnetservice.driver.DriverEnvironment;
import eu.cloudnetservice.driver.channel.ChannelMessage;
import eu.cloudnetservice.driver.channel.ChannelMessageSender;
import eu.cloudnetservice.driver.impl.junit.EnableServicesInject;
import eu.cloudnetservice.driver.inject.InjectionLayer;
import eu.cloudnetservice.driver.network.buffer.DataBuf;
import eu.cloudnetservice.driver.provider.CloudMessenger;
import java.util.Collections;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

@EnableServicesInject
public class DefaultChunkedFileQueryBuilderTest {

  @Test
  void testQueryReturnsNullWhenTransferDoesNotStart() throws Exception {
    var componentInfo = Mockito.mock(ComponentInfo.class);
    Mockito.when(componentInfo.componentName()).thenReturn("node");
    Mockito.when(componentInfo.environment()).thenReturn(DriverEnvironment.NODE);

    var response = new ChannelMessage(
      false,
      false,
      "",
      "",
      DataBuf.empty().writeBoolean(false),
      ChannelMessageSender.of("node", DriverEnvironment.NODE),
      Collections.emptyList()
    );
    var messenger = Mockito.mock(CloudMessenger.class);
    Mockito
      .when(messenger.sendSingleChannelMessageQueryAsync(Mockito.any(ChannelMessage.class)))
      .thenReturn(CompletableFuture.completedFuture(response));

    var layer = InjectionLayer.boot();
    var bindingBuilder = layer.injector().createBindingBuilder();
    layer.install(bindingBuilder.bind(ComponentInfo.class).toInstance(componentInfo));
    layer.install(bindingBuilder.bind(CloudMessenger.class).toInstance(messenger));

    var result = new DefaultChunkedFileQueryBuilder()
      .dataIdentifier("remote_templates_zip_template")
      .requestFromNode("node")
      .query()
      .get(5, TimeUnit.SECONDS);

    Assertions.assertNull(result);
  }
}
