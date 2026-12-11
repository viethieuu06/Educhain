/** Moi loi goi /api/* duoc chuyen tiep toi API Gateway (GATEWAY_URL) - trinh duyet chi noi chuyen voi mot nguon. */
const gateway = process.env.GATEWAY_URL || 'http://localhost:8080';

export default {
  // Docker build dat NEXT_OUTPUT=standalone de dong goi gon; chay tren may dung npm run dev / npm run start
  output: process.env.NEXT_OUTPUT || undefined,
  reactStrictMode: true,
  async rewrites() {
    return [{ source: '/api/:path*', destination: `${gateway}/api/:path*` }];
  },
};
