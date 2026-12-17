package com.warehouse.inventory.controller;

import com.warehouse.inventory.common.Result;
import com.warehouse.inventory.dto.ProductDtos;
import com.warehouse.inventory.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public Result<List<ProductDtos.Response>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Boolean active) {
        return Result.ok(productService.list(keyword, active));
    }

    @GetMapping("/{id}")
    public Result<ProductDtos.Response> get(@PathVariable Long id) {
        return Result.ok(productService.get(id));
    }

    @PostMapping
    public Result<ProductDtos.Response> create(@Valid @RequestBody ProductDtos.CreateRequest request) {
        return Result.ok("商品档案创建成功", productService.create(request));
    }

    @PutMapping("/{id}")
    public Result<ProductDtos.Response> update(@PathVariable Long id,
                                               @Valid @RequestBody ProductDtos.UpdateRequest request) {
        return Result.ok("商品档案更新成功", productService.update(id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> archive(@PathVariable Long id) {
        productService.archive(id);
        return Result.ok("商品档案已删除");
    }

    @PostMapping("/{id}/restore")
    public Result<ProductDtos.Response> restore(@PathVariable Long id) {
        return Result.ok("商品档案已恢复", productService.restore(id));
    }
}
