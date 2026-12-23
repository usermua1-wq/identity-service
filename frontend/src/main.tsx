import { App as AntApp, ConfigProvider } from 'antd';
import viVN from 'antd/locale/vi_VN';
import dayjs from 'dayjs';
import 'dayjs/locale/vi';
import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router-dom';
import { App } from './App';
import { AuthProvider } from './auth/AuthContext';
import './index.css';

dayjs.locale('vi');

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ConfigProvider
      locale={viVN}
      theme={{
        token: { fontFamily: 'var(--font-sans)', fontFamilyCode: 'var(--font-mono)' },
        components: {
          // Cell borders are in index.css: antd can only turn them on table by table.
          Table: {
            headerBg: '#cfe4ff',
            headerColor: '#0b3a75',
            headerSplitColor: 'transparent',
            borderColor: '#c9d3e0',
            rowHoverBg: '#f0f7ff',
          },
        },
      }}
    >
      <AntApp>
        <BrowserRouter>
          <AuthProvider>
            <App />
          </AuthProvider>
        </BrowserRouter>
      </AntApp>
    </ConfigProvider>
  </StrictMode>,
);
