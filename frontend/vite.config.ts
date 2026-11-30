import { defineConfig, loadEnv } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, '..', 'SERVER_');
  const apiTarget = `http://localhost:${env.SERVER_PORT || '8080'}`;

  return {
    plugins: [react()],
    server: {
      host: '127.0.0.1',
      proxy: {
        '/api': apiTarget,
        '/actuator': apiTarget,
      },
    },
  };
});
