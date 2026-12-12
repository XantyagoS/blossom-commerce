import type { ReactNode } from 'react';
import { Link, NavLink, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { useCart } from '../cart/CartContext';
import Logo from './Logo';

export default function Layout() {
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const { cart } = useCart();
  const { pathname } = useLocation();
  // Como en el diseño, login y registro van sin cabecera: el logo está en la propia tarjeta.
  const bare = !isAuthenticated && (pathname === '/login' || pathname === '/register');

  return (
    <div className="app">
      <a href="#main" className="skip-link">
        Skip to content
      </a>
      {!bare && (
      <header className="app-header">
        <Link to="/" aria-label="Blossom, go to products">
          <Logo />
        </Link>
        <nav aria-label="Main" className="main-nav">
          <NavLink to="/" end>
            Products
          </NavLink>
          {isAuthenticated ? (
            <>
              <NavLink to="/orders">Orders</NavLink>
              <NavLink to="/cart">Cart ({cart?.totalItems ?? 0})</NavLink>
              {isAdmin && <NavLink to="/admin/products">Admin</NavLink>}
              <span className="user-email">
                {user?.email}
                {isAdmin && ' · admin'}
              </span>
              <button type="button" className="link-button" onClick={logout}>
                Log out
              </button>
            </>
          ) : (
            <>
              <NavLink to="/login">Log in</NavLink>
              <NavLink to="/register">Create account</NavLink>
            </>
          )}
        </nav>
      </header>
      )}
      <Outlet />
    </div>
  );
}

/** Contenedor de página con el ancho del diseño (1120px, o 880px en carrito y pedidos). */
export function Page({ children, narrow = false }: { children: ReactNode; narrow?: boolean }) {
  return (
    <main id="main" className={narrow ? 'page narrow' : 'page'}>
      {children}
    </main>
  );
}
