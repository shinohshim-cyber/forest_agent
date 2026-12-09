package com.forestagent.exception;

public class UpstreamException extends RuntimeException {
    public UpstreamException() {
        super("분석 서버에 연결할 수 없습니다. 실행 상태를 확인해주세요.");
    }
}
