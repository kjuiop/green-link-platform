package com.greenlink.core.application.order.usecase;

import com.greenlink.core.application.order.dto.OrderAmountPreview;
import com.greenlink.core.application.order.dto.PreviewOrderAmountCommand;

public interface PreviewOrderAmountUseCase {

    OrderAmountPreview preview(PreviewOrderAmountCommand cmd);
}
