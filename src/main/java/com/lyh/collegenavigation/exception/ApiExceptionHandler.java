package com.lyh.collegenavigation.exception;
import com.lyh.collegenavigation.common.Result;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.dao.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
@RestControllerAdvice
public class ApiExceptionHandler {
 @ExceptionHandler(ResponseStatusException.class) public ResponseEntity<Result> business(ResponseStatusException e){return ResponseEntity.status(e.getStatus()).body(Result.error(e.getReason()==null?"请求失败":e.getReason()));}
 @ExceptionHandler({IllegalArgumentException.class,HttpMessageNotReadableException.class,MethodArgumentTypeMismatchException.class,MissingServletRequestParameterException.class}) public ResponseEntity<Result> invalid(Exception e){return ResponseEntity.badRequest().body(Result.error(e instanceof IllegalArgumentException?e.getMessage():"请求参数或JSON格式不正确"));}
 @ExceptionHandler(DuplicateKeyException.class) public ResponseEntity<Result> duplicate(){return ResponseEntity.status(409).body(Result.error("记录已存在，请勿重复提交"));}
 @ExceptionHandler(DataIntegrityViolationException.class) public ResponseEntity<Result> constraint(){return ResponseEntity.badRequest().body(Result.error("数据不符合字段约束，请检查输入"));}
}
