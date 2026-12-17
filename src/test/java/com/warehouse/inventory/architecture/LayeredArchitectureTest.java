package com.warehouse.inventory.architecture;

import com.warehouse.inventory.model.Product;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayeredArchitectureTest {
    private static final Path SOURCE_ROOT = Path.of("src/main/java/com/warehouse/inventory");

    @Test
    void controllersOnlyDependOnServiceLayerAndNeverOnRepositories() throws IOException {
        List<String> sources = readSources(SOURCE_ROOT.resolve("controller"));
        assertFalse(sources.isEmpty());
        for (String source : sources) {
            assertFalse(source.contains(".repository."), "Controller 不得直接依赖 Repository");
            assertTrue(source.contains(".service."), "Controller 应通过 Service 完成业务调用");
        }
    }

    @Test
    void serviceLayerDoesNotDependOnPresentationLayer() throws IOException {
        List<String> sources = readSources(SOURCE_ROOT.resolve("service"));
        assertFalse(sources.isEmpty());
        for (String source : sources) {
            assertFalse(source.contains(".controller."), "Service 不得反向依赖 Controller");
        }
    }

    @Test
    void repositoryLayerDoesNotDependOnServiceOrController() throws IOException {
        List<String> sources = readSources(SOURCE_ROOT.resolve("repository"));
        assertFalse(sources.isEmpty());
        for (String source : sources) {
            assertFalse(source.contains(".service."), "Repository 不得依赖 Service");
            assertFalse(source.contains(".controller."), "Repository 不得依赖 Controller");
        }
    }

    @Test
    void productExposesNoPublicStockSetter() {
        List<String> mutators = Arrays.stream(Product.class.getMethods())
                .map(Method::getName)
                .filter(name -> name.startsWith("set") && name.toLowerCase().contains("stock"))
                .toList();
        assertTrue(mutators.isEmpty(), "库存字段不能暴露公开 setter");
    }

    private List<String> readSources(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            return paths.filter(path -> path.toString().endsWith(".java"))
                    .map(path -> {
                        try {
                            return Files.readString(path, StandardCharsets.UTF_8);
                        } catch (IOException ex) {
                            throw new IllegalStateException(ex);
                        }
                    })
                    .toList();
        }
    }
}
