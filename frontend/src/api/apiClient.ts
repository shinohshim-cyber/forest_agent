import axios from 'axios';
import type { ApiError } from '../models/health';

export class ApiRequestError extends Error {
  constructor(public readonly detail: ApiError) {
    super(detail.message);
    this.name = 'ApiRequestError';
  }
}

export const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 30_000,
});

apiClient.interceptors.response.use(
  (response) => response,
  (error: unknown) => {
    const detail: ApiError = {
      code: 'NETWORK_ERROR',
      message: '서버에 연결할 수 없습니다. 실행 상태를 확인해주세요.',
      requestId: null,
      details: null,
    };
    if (axios.isAxiosError(error)) {
      const body = error.response?.data;
      detail.code = typeof body?.code === 'string' ? body.code : error.code || detail.code;
      detail.message = typeof body?.message === 'string' ? body.message : detail.message;
      detail.requestId = typeof body?.requestId === 'string' ? body.requestId : null;
    }
    return Promise.reject(new ApiRequestError(detail));
  },
);
