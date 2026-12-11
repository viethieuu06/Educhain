import '@fontsource/be-vietnam-pro/400.css';
import '@fontsource/be-vietnam-pro/500.css';
import '@fontsource/be-vietnam-pro/600.css';
import '@fontsource/noto-serif/500.css';
import './globals.css';

export const metadata = {
  title: 'EduChain - Xác minh văn bằng điện tử',
  description: 'Hệ thống xác minh văn bằng điện tử dựa trên blockchain',
};

export default function RootLayout({ children }) {
  return (
    <html lang="vi">
      <body>{children}</body>
    </html>
  );
}
