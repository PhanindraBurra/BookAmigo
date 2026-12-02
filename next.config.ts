import type { NextConfig } from "next";

const nextConfig: NextConfig = {
  // public/.well-known/assetlinks.json doesn't reliably survive some
  // production build/copy pipelines (dotfolders get dropped), so it's
  // served by a real route handler instead and rewritten to the path
  // Android's Digital Asset Links verifier actually requests.
  async rewrites() {
    return [
      {
        source: "/.well-known/assetlinks.json",
        destination: "/api/assetlinks",
      },
    ];
  },
};

export default nextConfig;
