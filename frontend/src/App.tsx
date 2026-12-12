import { Link, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './auth/AuthContext';
import { RequireAdmin, RequireAuth } from './auth/guards';
import { CartProvider } from './cart/CartContext';
import Layout, { Page } from './components/Layout';
import { EditProductPage, AdminProductsPage, NewProductPage } from './pages/admin/AdminPages';
import { LoginPage, RegisterPage } from './pages/AuthPages';
import { CartPage, CheckoutPage } from './pages/CartPages';
import { CatalogPage, ProductDetailPage } from './pages/CatalogPages';
import { OrderDetailPage, OrdersPage } from './pages/OrderPages';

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
      <CartProvider>
        <Routes>
          <Route element={<Layout />}>
            <Route index element={<CatalogPage />} />
            <Route path="products/:id" element={<ProductDetailPage />} />
            <Route path="login" element={<LoginPage />} />
            <Route path="register" element={<RegisterPage />} />
            <Route path="cart" element={<RequireAuth><CartPage /></RequireAuth>} />
            <Route path="checkout" element={<RequireAuth><CheckoutPage /></RequireAuth>} />
            <Route path="orders" element={<RequireAuth><OrdersPage /></RequireAuth>} />
            <Route path="orders/:id" element={<RequireAuth><OrderDetailPage /></RequireAuth>} />
            <Route path="admin/products" element={<RequireAdmin><AdminProductsPage /></RequireAdmin>} />
            <Route path="admin/products/new" element={<RequireAdmin><NewProductPage /></RequireAdmin>} />
            <Route path="admin/products/:id/edit" element={<RequireAdmin><EditProductPage /></RequireAdmin>} />
            <Route path="*" element={<NotFound />} />
          </Route>
        </Routes>
      </CartProvider>
    </AuthProvider>
  );
}
