package inf_system.lab2.bars.web;

import inf_system.lab2.bars.client.LabWorkClient;
import inf_system.lab2.bars.model.ErrorResponse;
import inf_system.lab2.bars.service.BarsService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BarsService.BadRequestException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(BarsService.BadRequestException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(BarsService.NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(BarsService.NotFoundException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(BarsService.ConflictException.class)
    public ResponseEntity<ErrorResponse> handleConflict(BarsService.ConflictException ex) {
        return build(HttpStatus.CONFLICT, ex.getMessage());
    }

    @ExceptionHandler(LabWorkClient.BadUpstreamRequestException.class)
    public ResponseEntity<ErrorResponse> handleUpstreamBadRequest(LabWorkClient.BadUpstreamRequestException ex) {
        return build(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(LabWorkClient.NotFoundUpstreamException.class)
    public ResponseEntity<ErrorResponse> handleUpstreamNotFound(LabWorkClient.NotFoundUpstreamException ex) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler(LabWorkClient.UpstreamFailureException.class)
    public ResponseEntity<ErrorResponse> handleUpstreamFailure(LabWorkClient.UpstreamFailureException ex) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage());
    }

    @ExceptionHandler({MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class,
            IllegalArgumentException.class})
    public ResponseEntity<ErrorResponse> handleInvalidRequest(Exception ex) {
        return build(HttpStatus.BAD_REQUEST, "Некорректные параметры запроса");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneric(Exception ex) {
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервера");
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String message) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(status.value(), message));
    }
}
