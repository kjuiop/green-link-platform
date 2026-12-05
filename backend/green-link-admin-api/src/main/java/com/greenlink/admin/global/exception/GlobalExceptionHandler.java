package com.greenlink.admin.global.exception;

import com.greenlink.core.global.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.Map;
import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final Map<String, String> FIELD_LABELS = Map.ofEntries(
        Map.entry("category", "상품 종류"),
        Map.entry("companyName", "업체명"),
        Map.entry("deliveryDate", "배송일"),
        Map.entry("deliveryTimeType", "배송시간 유형"),
        Map.entry("loginId", "아이디"),
        Map.entry("managerName", "담당자명"),
        Map.entry("name", "이름"),
        Map.entry("newPassword", "새 비밀번호"),
        Map.entry("ordererName", "주문자 성함"),
        Map.entry("ordererPhone", "주문자 연락처"),
        Map.entry("password", "비밀번호"),
        Map.entry("phone", "연락처"),
        Map.entry("price", "가격"),
        Map.entry("memo", "메모"),
        Map.entry("productName", "상품명"),
        Map.entry("quantity", "수량"),
        Map.entry("roles", "권한"),
        Map.entry("status", "상태"),
        Map.entry("unitPrice", "단가"),
        Map.entry("url", "경로"),
        Map.entry("vendorId", "수주업체")
    );

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusinessException(BusinessException e) {
        var errorCode = e.getErrorCode();
        return ResponseEntity
            .status(HttpStatus.valueOf(errorCode.getStatus()))
            .body(new ErrorResponse(errorCode.getCode(), errorCode.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
            .map(this::toMessage)
            .collect(Collectors.joining(", "));
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", message.isBlank() ? "잘못된 요청입니다." : message));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException e) {
        log.warn("Unreadable request body: {}", e.getMessage());
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "요청 형식이 올바르지 않습니다."));
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> handleMissingPart(MissingServletRequestPartException e) {
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "필수 요청 항목이 누락되었습니다: " + e.getRequestPartName()));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSize(MaxUploadSizeExceededException e) {
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", "첨부 파일 용량이 너무 큽니다. 파일당 10MB 이하로 첨부해주세요."));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException e) {
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_PARAM", e.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalState(IllegalStateException e) {
        return ResponseEntity.badRequest()
            .body(new ErrorResponse("INVALID_STATE", e.getMessage()));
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

    private String toMessage(FieldError f) {
        String field = f.getField().replaceAll("\\[\\d+]", "");
        String last = field.substring(field.lastIndexOf('.') + 1);
        String label = FIELD_LABELS.getOrDefault(last, last);
        Object[] args = f.getArguments() == null ? new Object[0] : f.getArguments();
        String reason = switch (f.getCode() == null ? "" : f.getCode()) {
            case "NotBlank", "NotNull" -> "필수 입력 항목입니다";
            case "Min" -> args.length > 1 ? args[1] + " 이상이어야 합니다" : "입력값 범위를 확인해 주세요";
            case "Size" -> sizeMessage(args);
            default -> f.getDefaultMessage();
        };
        return label + ": " + reason;
    }

    private String sizeMessage(Object[] args) {
        if (args.length < 3 || !(args[1] instanceof Number max) || !(args[2] instanceof Number min)) {
            return "입력값 길이를 확인해 주세요";
        }
        boolean hasMin = min.intValue() > 0;
        boolean hasMax = max.intValue() < Integer.MAX_VALUE;
        if (hasMin && hasMax) return min + "~" + max + "자여야 합니다";
        if (hasMin) return min + "자 이상이어야 합니다";
        if (hasMax) return max + "자 이하여야 합니다";
        return "입력값 길이를 확인해 주세요";
    }
}
