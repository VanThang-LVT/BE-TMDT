package com.lvt.tmdt.event;

import com.lvt.tmdt.entity.Product;
import com.lvt.tmdt.entity.ProductVariant;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

@Getter
public class ProductStockChangedEvent extends ApplicationEvent {

    private final Product product;
    private final ProductVariant variant;
    private final int newStock;

    public ProductStockChangedEvent(Object source, Product product, ProductVariant variant, int newStock) {
        super(source);
        this.product = product;
        this.variant = variant;
        this.newStock = newStock;
    }
}
