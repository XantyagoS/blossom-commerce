import { Link, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import Layout, { Page } from './components/Layout';
import { LoginPage, RegisterPage } from './pages/AuthPages';

function Home() {
  return (
    <Page>
      <h1>Blossom Commerce</h1>
      <p>The product catalog is coming soon.</p>
    </Page>
  );
}

function NotFound() {
  return (
    <Page>
      <h1>Page not found</h1>
      <p>
        The page you are looking for does not exist. <Link to="/">Back to products</Link>
      </p>
    </Page>
  );
}

export default function App() {
  return (
    <AuthProvider>
      <Routes>
        <Route element={<Layout />}>
          <Route index element={<Home />} />
          <Route path="login" element={<LoginPage />} />
          <Route path="register" element={<RegisterPage />} />
          <Route path="*" element={<NotFound />} />
        </Route>
      </Routes>
    </AuthProvider>
  );
}
