import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AxiosHeaders } from 'axios';
import MockAdapter from 'axios-mock-adapter';
import { message } from 'ant-design-vue';
import { ERROR_CODES } from './errorCode';
import { http, request, TRACE_HEADER } from './request';

vi.mock('ant-design-vue', () => ({
  message: {
    error: vi.fn(),
    success: vi.fn(),
    info: vi.fn(),
    warning: vi.fn(),
  },
}));

const errorMessageMock = vi.mocked(message.error);
let mockAdapter: MockAdapter;

beforeEach((): void => {
  mockAdapter = new MockAdapter(http);
  errorMessageMock.mockClear();
});

afterEach((): void => {
  mockAdapter.restore();
});

describe('api/request 拦截器', () => {
  it('code=0 时只返回 data，并注入 32 位 X-Trace-Id 请求头', async () => {
    mockAdapter.onGet('/actuator/health').reply((config) => {
      const headers: AxiosHeaders = AxiosHeaders.from(
        config.headers as unknown as Record<string, string>,
      );
      expect(headers.get(TRACE_HEADER)).toMatch(/^[0-9a-f]{32}$/);
      return [
        200,
        {
          code: ERROR_CODES.SUCCESS,
          message: '成功',
          data: { status: 'UP' },
          traceId: 'body-trace',
        },
      ];
    });

    const data: { status: string } = await request.get<{ status: string }>('/actuator/health');

    expect(data).toEqual({ status: 'UP' });
    expect(errorMessageMock).not.toHaveBeenCalled();
  });

  it('code=2001 时弹出中文提示并 reject，不进入业务 then', async () => {
    mockAdapter.onGet('/not-exist').reply(200, {
      code: ERROR_CODES.BOOK_NOT_FOUND,
      message: '书籍不存在',
      data: null,
      traceId: 'trace-2001',
    });
    const thenSpy = vi.fn();

    await expect(request.get('/not-exist').then(thenSpy)).rejects.toMatchObject({
      code: ERROR_CODES.BOOK_NOT_FOUND,
      message: '书籍不存在',
      traceId: 'trace-2001',
    });

    expect(thenSpy).not.toHaveBeenCalled();
    expect(errorMessageMock).toHaveBeenCalledTimes(1);
    expect(errorMessageMock).toHaveBeenCalledWith('书籍不存在');
  });

  it('code=9001 时固定提示「系统繁忙，请稍后重试」，不泄漏后端细节', async () => {
    mockAdapter.onPost('/boom').reply(200, {
      code: ERROR_CODES.INTERNAL_ERROR,
      message: 'java.lang.IllegalStateException: boom',
      data: null,
      traceId: 'trace-9001',
    });

    await expect(request.post('/boom')).rejects.toMatchObject({ code: ERROR_CODES.INTERNAL_ERROR });
    expect(errorMessageMock).toHaveBeenCalledWith('系统繁忙，请稍后重试');
  });

  it('响应体无 traceId 时从 X-Trace-Id 响应头读取', async () => {
    mockAdapter
      .onGet('/unsafe')
      .reply(
        200,
        { code: ERROR_CODES.FILE_TYPE_INVALID, message: '', data: null, traceId: '' },
        { 'X-Trace-Id': 'header-trace' },
      );

    await expect(request.get('/unsafe')).rejects.toMatchObject({
      code: ERROR_CODES.FILE_TYPE_INVALID,
      message: '文件类型不支持',
      traceId: 'header-trace',
    });
  });

  it('响应体不符合 Result 契约时按内部错误 reject', async () => {
    mockAdapter.onGet('/bad-shape').reply(200, { ok: true });

    await expect(request.get('/bad-shape')).rejects.toMatchObject({
      code: ERROR_CODES.INTERNAL_ERROR,
    });
    expect(errorMessageMock).toHaveBeenCalledWith('系统繁忙，请稍后重试');
  });
});
