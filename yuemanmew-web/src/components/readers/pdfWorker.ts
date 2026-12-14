import { GlobalWorkerOptions } from 'pdfjs-dist';
import workerUrl from 'pdfjs-dist/build/pdf.worker.min.mjs?url';

/**
 * pdf.js worker 注册（副作用模块）。
 * 使用 Vite ?url 资源导入，构建期解析产物地址；测试环境由 vi.mock('./pdfWorker') 屏蔽。
 */
GlobalWorkerOptions.workerSrc = workerUrl;
