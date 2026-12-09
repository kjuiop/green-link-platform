package com.greenlink.shop.global.exception;

import com.greenlink.shopcore.application.order.dto.DuplicateCandidate;
import com.greenlink.shopcore.application.order.exception.DuplicateOrderSuspectedException;
import com.greenlink.shopcore.global.exception.ShopBusinessException;
import com.greenlink.shopcore.global.exception.ShopErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 비슷한 주문(#1083) — 409 와 함께 후보를 보낸다. 팝업이 비교창을 띄운다 */
    @ExceptionHandler(DuplicateOrderSuspectedException.class)
    public ResponseEntity<DuplicateOrderResponse> handleDuplicateOrder(DuplicateOrderSuspectedException e) {
        var errorCode = e.getErrorCode();
        return ResponseEntity.status(HttpStatus.valueOf(errorCode.getStatus()))
            .body(new DuplicateOrderResponse(errorCode.getCode(), e.getMessage(), e.getCandidates()));
    }

    public record DuplicateOrderResponse(String code, String message, java.util.List<DuplicateCandidate> candidates) {}

    @ExceptionHandler(ShopBusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(ShopBusinessException e) {
        var errorCode = e.getErrorCode();
        return ResponseEntity
            .status(HttpStatus.valueOf(errorCode.getStatus()))
            .body(new ErrorResponse(errorCode.getCode(), e.getMessage()));
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> handleOptimisticLock(ObjectOptimisticLockingFailureException e) {
        log.warn("Optimistic lock conflict: {}", e.getMessage());
        var errorCode = ShopErrorCode.SALE_SETTING_CONFLICT;
        return ResponseEntity.status(HttpStatus.valueOf(errorCode.getStatus()))
            .body(new ErrorResponse(errorCode.getCode(), errorCode.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "잘못된 요청입니다."));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("Unreadable request body: {}", e.getMessage());
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "요청 형식이 올바르지 않습니다."));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleUploadTooLarge(MaxUploadSizeExceededException e) {
        var code = ShopErrorCode.ONURIM_DOCUMENT_INVALID;
        return ResponseEntity.status(HttpStatus.valueOf(code.getStatus()))
            .body(new ErrorResponse(code.getCode(), code.getMessage()));
    }

    @ExceptionHandler({MultipartException.class, MissingServletRequestPartException.class})
    public ResponseEntity<ErrorResponse> handleMultipart(Exception e) {
        log.warn("Invalid multipart request: {}", e.getMessage());
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "요청 형식이 올바르지 않습니다."));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        log.warn("Request parameter type mismatch: {}={}", e.getName(), e.getValue());
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "요청 값 형식이 올바르지 않습니다."));
    }

    /** 유니크 제약 충돌(동시에 같은 값 저장 등). 앞선 존재 확인을 빠져나간 경합이라 다시 시도하면 된다 */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException e) {
        log.warn("Data integrity violation: {}", e.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse("CONFLICT", "이미 처리되었거나 중복된 요청입니다. 새로고침 후 다시 시도해주세요."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleException(Exception e) {
        // Spring 요청 오류(없는 주소 404, 메서드 불일치 405, 필수 파라미터 누락 400 등)는 자기 상태 코드를 들고 있다
        if (e instanceof org.springframework.web.ErrorResponse framework
            && framework.getStatusCode().is4xxClientError()) {
            HttpStatusCode status = framework.getStatusCode();
            log.warn("Request rejected {}: {}", status.value(), e.getMessage());
            return ResponseEntity.status(status).body(clientError(status));
        }
        log.error("Unhandled exception", e);
        return ResponseEntity.internalServerError()
            .body(new ErrorResponse("INTERNAL_SERVER_ERROR", "서버 오류가 발생했습니다."));
    }

    private static ErrorResponse clientError(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> new ErrorResponse("NOT_FOUND", "요청한 주소를 찾을 수 없습니다.");
            case 405 -> new ErrorResponse("METHOD_NOT_ALLOWED", "지원하지 않는 요청 방식입니다.");
            case 406, 415 -> new ErrorResponse("UNSUPPORTED_MEDIA_TYPE", "지원하지 않는 요청 형식입니다.");
            default -> new ErrorResponse("INVALID_PARAM", "잘못된 요청입니다.");
        };
    }
}
