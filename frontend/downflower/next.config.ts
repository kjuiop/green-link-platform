import type { NextConfig } from "next";

const API_URL = process.env.API_URL;

// #1172 rewrites 는 빌드 때 평가된다. Vercel 빌드에 API_URL 이 없으면 localhost 로 굳어 모든 API 가 깨지므로(#100)
// 배포를 실패시켜 기존 배포가 그대로 서비스되게 한다.
if (process.env.VERCEL && !API_URL) {
  throw new Error("API_URL 환경변수가 빌드에 없습니다 (Vercel Production/Preview 환경변수 확인)");
}
const BACKEND_URL = API_URL ?? "http://localhost:8080";

const nextConfig: NextConfig = {
  output: 'standalone',
  images: {
    remotePatterns: [
      { protocol: 'https', hostname: 'placehold.co' },
      { protocol: 'https', hostname: '*.s3.ap-northeast-2.amazonaws.com' },
      { protocol: 'https', hostname: 's3.ap-northeast-2.amazonaws.com' },
    ],
  },
  // #1172 API 는 Vercel 함수 대신 rewrites 로 백엔드에 바로 전달 (함수 CPU 사용 없음)
  async rewrites() {
    return [
      { source: "/api/public/:path*", destination: `${BACKEND_URL}/public/:path*` },
      { source: "/api/:path*", destination: `${BACKEND_URL}/api/:path*` },
    ];
  },
  turbopack: {
    rules: {
      "*.css": {
        loaders: ["@tailwindcss/turbopack"],
        as: "*.css",
      },
    },
  },
};

export default nextConfig;
