package com.blossom.commerce.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.blossom.commerce.dto.Money;
import com.blossom.commerce.dto.PageResponse;
import com.blossom.commerce.dto.ProductRequest;
import com.blossom.commerce.dto.ProductResponse;
import com.blossom.commerce.exception.BusinessException;
import com.blossom.commerce.exception.ResourceNotFoundException;
import com.blossom.commerce.model.Product;
import com.blossom.commerce.repository.CartItemRepository;
import com.blossom.commerce.repository.ProductRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    private ProductService productService;

    @BeforeEach
    void setUp() {
        productService = new ProductService(productRepository, cartItemRepository);
    }

    @Test
    void createTrimsFieldsAndSaves() {
        ProductRequest request = new ProductRequest("  Red Rose Bouquet  ", "  ", 129_900L, 5, " bouquets ", null);
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> withId(inv.getArgument(0), 1L));

        ProductResponse response = productService.create(request);

        ArgumentCaptor<Product> captor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(captor.capture());
        Product saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Red Rose Bouquet");
        assertThat(saved.getDescription()).isNull();
        assertThat(saved.getCategory()).isEqualTo("bouquets");
        assertThat(saved.getPrice()).isEqualTo(129_900L);
        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.price()).isEqualTo(new Money(129_900L, "USD", 2));
    }

    @Test
    void findByIdReturnsProduct() {
        when(productRepository.findById(7L)).thenReturn(Optional.of(product(7L, "Mini Succulent", 3)));

        ProductResponse response = productService.findById(7L);

        assertThat(response.name()).isEqualTo("Mini Succulent");
        assertThat(response.stock()).isEqualTo(3);
    }

    @Test
    void findByIdThrowsWhenMissing() {
        when(productRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @SuppressWarnings("unchecked")
    @Test
    void findAllMapsPage() {
        PageRequest pageable = PageRequest.of(0, 2);
        when(productRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(product(1L, "A", 1), product(2L, "B", 2)), pageable, 5));

        PageResponse<ProductResponse> page = productService.findAll("a", null, null, null, pageable);

        assertThat(page.content()).extracting(ProductResponse::name).containsExactly("A", "B");
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
    }

    @Test
    void findAllRejectsMinPriceAboveMaxPrice() {
        assertThatThrownBy(() -> productService.findAll(null, null, 500L, 100L, PageRequest.of(0, 10)))
                .isInstanceOf(BusinessException.class)
                .hasMessage("minPrice must not be greater than maxPrice");
        verify(productRepository, never()).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void findCategoriesDelegatesToRepository() {
        when(productRepository.findCategories()).thenReturn(List.of("bouquets", "plants"));

        assertThat(productService.findCategories()).containsExactly("bouquets", "plants");
    }

    @Test
    void updateReplacesFields() {
        Product existing = product(3L, "Old", 1);
        when(productRepository.findById(3L)).thenReturn(Optional.of(existing));
        when(productRepository.saveAndFlush(existing)).thenReturn(existing);

        ProductResponse response = productService.update(3L,
                new ProductRequest("New", "desc", 20_000L, 8, "seasonal", "http://img"));

        assertThat(response.name()).isEqualTo("New");
        assertThat(response.price().amount()).isEqualTo(20_000L);
        assertThat(response.stock()).isEqualTo(8);
        assertThat(response.imageUrl()).isEqualTo("http://img");
    }

    @Test
    void updateThrowsWhenMissing() {
        when(productRepository.findById(3L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(3L, new ProductRequest("X", null, 100L, 1, null, null)))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(productRepository, never()).saveAndFlush(any());
    }

    @Test
    void deleteRemovesExistingProduct() {
        Product existing = product(4L, "ToDelete", 1);
        when(productRepository.findById(4L)).thenReturn(Optional.of(existing));

        productService.delete(4L);

        verify(cartItemRepository).deleteByProductId(4L);
        verify(productRepository).delete(existing);
    }

    @Test
    void deleteThrowsWhenMissing() {
        when(productRepository.findById(4L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> productService.delete(4L)).isInstanceOf(ResourceNotFoundException.class);
        verify(cartItemRepository, never()).deleteByProductId(any());
        verify(productRepository, never()).delete(any(Product.class));
    }

    static Product product(Long id, String name, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(10_000L);
        product.setStock(stock);
        return product;
    }

    private static Product withId(Product product, Long id) {
        product.setId(id);
        return product;
    }
}
