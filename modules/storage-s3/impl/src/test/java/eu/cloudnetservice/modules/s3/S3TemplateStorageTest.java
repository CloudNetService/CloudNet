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

package eu.cloudnetservice.modules.s3;

import eu.cloudnetservice.driver.service.ServiceTemplate;
import eu.cloudnetservice.modules.s3.config.S3TemplateStorageConfig;
import eu.cloudnetservice.modules.s3.impl.S3TemplateStorage;
import eu.cloudnetservice.modules.s3.impl.S3TemplateStorageModule;
import eu.cloudnetservice.utils.base.io.ZipUtil;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S3TemplateStorageTest {

  // default rustfs port
  private static final int PORT = 9000;
  private static final ServiceTemplate TEMPLATE = ServiceTemplate.builder()
    .prefix("global")
    .name("proxy")
    .storage("s3")
    .build();

  @Container
  private static final GenericContainer<?> S3 = new GenericContainer<>("rustfs/rustfs:latest")
    .withExposedPorts(PORT)
    .withEnv("RUSTFS_ACCESS_KEY", "accesskey")
    .withEnv("RUSTFS_SECRET_KEY", "secretkey")
    .withEnv("RUSTFS_ADDRESS", ":" + PORT)
    .waitingFor(Wait.forListeningPort());

  private static S3TemplateStorage storage;

  @BeforeAll
  @SuppressWarnings("HttpUrlsUsage")
  static void setupServer() throws UnknownHostException {
    var runningAddress = InetAddress.getByName(S3.getHost()).getHostAddress();

    var module = Mockito.mock(S3TemplateStorageModule.class);
    Mockito.when(module.config()).thenReturn(new S3TemplateStorageConfig(
      "s3",
      "cn-testing",
      "us-east-1",
      "accesskey",
      "secretkey",
      String.format("http://%s:%d", runningAddress, S3.getMappedPort(PORT)),
      false,
      false,
      true,
      true,
      false));

    storage = new S3TemplateStorage(module);
  }

  @AfterAll
  static void closeStorage() {
    storage.close();
  }

  @Test
  @Order(0)
  void testTemplateCreation() {
    Assertions.assertTrue(storage.create(TEMPLATE));
    Assertions.assertTrue(storage.createFile(TEMPLATE, "spigot.yml"));
    Assertions.assertTrue(storage.hasFile(TEMPLATE, "spigot.yml"));

    Assertions.assertTrue(storage.createFile(TEMPLATE, "deep/rummel.yml"));
    Assertions.assertTrue(storage.hasFile(TEMPLATE, "deep/rummel.yml"));
  }

  @Test
  @Order(10)
  void testHasTemplate() {
    Assertions.assertTrue(storage.contains(TEMPLATE));
    Assertions.assertFalse(storage.contains(ServiceTemplate.builder()
      .prefix("hello")
      .name("world")
      .storage("s3")
      .build()));
  }

  @Test
  @Order(20)
  void testNewOutputStream() throws IOException {
    try (var stream = storage.newOutputStream(TEMPLATE, "test.txt")) {
      Assertions.assertNotNull(stream);
      stream.write("Hello".getBytes(StandardCharsets.UTF_8));
    }

    Assertions.assertTrue(storage.hasFile(TEMPLATE, "test.txt"));
    try (var stream = storage.newInputStream(TEMPLATE, "test.txt")) {
      Assertions.assertNotNull(stream);
      Assertions.assertEquals("Hello", new String(stream.readAllBytes(), StandardCharsets.UTF_8));
    }

    try (var stream = storage.newOutputStream(TEMPLATE, "test/test.txt")) {
      Assertions.assertNotNull(stream);
      stream.write("Hello".getBytes(StandardCharsets.UTF_8));
    }

    Assertions.assertTrue(storage.hasFile(TEMPLATE, "test/test.txt"));
    try (var stream = storage.newInputStream(TEMPLATE, "test/test.txt")) {
      Assertions.assertNotNull(stream);
      Assertions.assertEquals("Hello", new String(stream.readAllBytes(), StandardCharsets.UTF_8));
    }
  }

  @Test
  @Order(30)
  void testAppendOutputStream() throws IOException {
    try (var stream = storage.appendOutputStream(TEMPLATE, "test.txt")) {
      Assertions.assertNotNull(stream);
      stream.write("World".getBytes(StandardCharsets.UTF_8));
    }

    Assertions.assertTrue(storage.hasFile(TEMPLATE, "test.txt"));
    try (var stream = storage.newInputStream(TEMPLATE, "test.txt")) {
      Assertions.assertNotNull(stream);
      Assertions.assertEquals("HelloWorld", new String(stream.readAllBytes(), StandardCharsets.UTF_8));
    }
  }

  @Test
  @Order(40)
  void testNewInputStream() throws IOException {
    try (var stream = storage.newInputStream(TEMPLATE, "test.txt")) {
      Assertions.assertNotNull(stream);
      Assertions.assertArrayEquals(stream.readAllBytes(), "HelloWorld".getBytes(StandardCharsets.UTF_8));
    }
  }

  @Test
  @Order(50)
  void testFileGetFileInfo() {
    var info = storage.fileInfo(TEMPLATE, "spigot.yml");
    Assertions.assertNotNull(info);
    Assertions.assertEquals(0, info.size());
    Assertions.assertEquals("spigot.yml", info.path());
    Assertions.assertEquals("spigot.yml", info.name());
  }

  @Test
  @Order(60)
  void testDeleteFile() {
    Assertions.assertTrue(storage.deleteFile(TEMPLATE, "spigot.yml"));
    Assertions.assertFalse(storage.hasFile(TEMPLATE, "spigot.yml"));
  }

  @Test
  @Order(70)
  void testCreateDirectory() {
    Assertions.assertTrue(storage.createDirectory(TEMPLATE, "hello"));
    Assertions.assertTrue(storage.createFile(TEMPLATE, "hello/test.txt"));
    Assertions.assertTrue(storage.hasFile(TEMPLATE, "hello/test.txt"));
  }

  @Test
  @Order(80)
  void testFileListingNonDeep() {
    var files = storage.listFiles(TEMPLATE, "hello", false);
    Assertions.assertNotNull(files);
    Assertions.assertEquals(1, files.size());

    var info = files.iterator().next();
    Assertions.assertEquals(0, info.size());
    Assertions.assertEquals("test.txt", info.name());
    Assertions.assertTrue(info.path().endsWith("hello/test.txt"));
  }

  @Test
  @Order(90)
  void testFileListingDeep() {
    var files = storage.listFiles(TEMPLATE, "", true);
    Assertions.assertNotNull(files);
    Assertions.assertEquals(4, files.size());
  }

  @Test
  @Order(100)
  void testTemplateListing() {
    var templates = storage.templates();
    Assertions.assertEquals(1, templates.size());
    Assertions.assertEquals(TEMPLATE, templates.iterator().next());
  }

  @Test
  @Order(110)
  void testTemplateDelete() {
    Assertions.assertTrue(storage.delete(TEMPLATE));
    Assertions.assertFalse(storage.contains(TEMPLATE));
    Assertions.assertFalse(storage.hasFile(TEMPLATE, "test.txt"));
  }

  @Test
  @Order(120)
  void testDeleteMissingTemplate() {
    Assertions.assertTrue(storage.delete(template("missing", "template")));
  }

  @Test
  @Order(130)
  void testCopyIntoNewTemplate(@TempDir Path source) throws IOException {
    Files.writeString(source.resolve("server.properties"), "motd=hello");
    Files.createDirectories(source.resolve("plugins/Test"));
    Files.writeString(source.resolve("plugins/Test/config.yml"), "hello: world");

    // same steps as the template copy command
    var target = template("copy", "target");
    Assertions.assertTrue(storage.delete(target));
    Assertions.assertTrue(storage.create(target));
    try (var stream = new ZipInputStream(ZipUtil.zipToStream(source))) {
      Assertions.assertTrue(storage.deploy(target, stream));
    }

    Assertions.assertEquals("motd=hello", readFile(target, "server.properties"));
    Assertions.assertEquals("hello: world", readFile(target, "plugins/Test/config.yml"));
  }

  @Test
  @Order(140)
  void testTemplatesWithSameNamePrefixAreIsolated(@TempDir Path target) throws IOException {
    var lobby = template("isolated", "lobby");
    var lobby2 = template("isolated", "lobby2");
    var lobbyOld = template("isolated", "lobby-old");
    writeFile(lobby, "a.txt", "a");
    writeFile(lobby2, "b.txt", "b");
    writeFile(lobbyOld, "c/d.txt", "d");

    Assertions.assertTrue(storage.pull(lobby, target));
    Assertions.assertEquals(Map.of("a.txt", "a"), readTree(target));

    Assertions.assertTrue(storage.delete(lobby));
    Assertions.assertFalse(storage.contains(lobby));
    Assertions.assertTrue(storage.hasFile(lobby2, "b.txt"));
    Assertions.assertTrue(storage.hasFile(lobbyOld, "c/d.txt"));
  }

  @Test
  @Order(150)
  void testTemplateWithMoreThanThousandFiles(@TempDir Path source, @TempDir Path target) throws IOException {
    var fileCount = 1100;
    for (var i = 0; i < fileCount; i++) {
      Files.writeString(source.resolve("file-" + i + ".txt"), Integer.toString(i));
    }

    var template = template("large", "template");
    Assertions.assertTrue(storage.deployDirectory(template, source, null));
    Assertions.assertEquals(fileCount, storage.listFiles(template, "", true).size());

    Assertions.assertTrue(storage.pull(template, target));
    Assertions.assertEquals(fileCount, readTree(target).size());

    Assertions.assertTrue(storage.delete(template));
    Assertions.assertFalse(storage.contains(template));
  }

  private static ServiceTemplate template(String prefix, String name) {
    return ServiceTemplate.builder().prefix(prefix).name(name).storage("s3").build();
  }

  private static void writeFile(ServiceTemplate template, String path, String content) throws IOException {
    try (var stream = storage.newOutputStream(template, path)) {
      Assertions.assertNotNull(stream);
      stream.write(content.getBytes(StandardCharsets.UTF_8));
    }
  }

  private static String readFile(ServiceTemplate template, String path) throws IOException {
    try (var stream = storage.newInputStream(template, path)) {
      Assertions.assertNotNull(stream);
      return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static Map<String, String> readTree(Path root) throws IOException {
    try (var files = Files.walk(root)) {
      return files.filter(Files::isRegularFile).collect(Collectors.toMap(
        path -> root.relativize(path).toString().replace('\\', '/'),
        path -> {
          try {
            return Files.readString(path);
          } catch (IOException exception) {
            throw new IllegalStateException(exception);
          }
        }));
    }
  }
}
