package com.lvt.tmdt.service.intf;

public interface AiModerationService {
    void moderateProductAsync(Integer productId, String fullText);
}
