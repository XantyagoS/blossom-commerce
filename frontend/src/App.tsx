import { Link, Route, Routes } from 'react-router-dom';

function Home() {
  return (
    <section>
      <h1>Blossom Commerce</h1>
      <p>Andamiaje inicial del frontend. Aquí irá el catálogo de productos.</p>
    </section>
  );
}

function NotFound() {
  return (
    <section>
      <h1>404</h1>
      <p>La página que buscas no existe.</p>
    </section>
  );
}

export default function App() {
  return (
    <>
      <header className="app-header">
        <Link to="/" className="brand">
          🌸 Blossom
        </Link>
      </header>
      <main className="app-main">
        <Routes>
          <Route path="/" element={<Home />} />
          <Route path="*" element={<NotFound />} />
        </Routes>
      </main>
    </>
  );
}
