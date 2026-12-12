import { fireEvent, render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { ProductImage } from './Status';

describe('ProductImage', () => {
  it('muestra la imagen del producto cuando la tiene', () => {
    render(<ProductImage src="https://cdn.example.com/rose.jpg" alt="Rose" />);
    const img = screen.getByRole('img', { name: 'Rose' });
    expect(img).toHaveAttribute('src', 'https://cdn.example.com/rose.jpg');
    expect(img).not.toHaveAttribute('data-default');
  });

  it('usa la imagen por defecto si no hay imageUrl', () => {
    render(<ProductImage src={null} alt="Rose" />);
    expect(screen.getByRole('img', { name: 'Rose' })).toHaveAttribute('data-default', 'true');
  });

  it('cambia a la imagen por defecto si la imagen no carga', () => {
    render(<ProductImage src="https://cdn.example.com/broken.jpg" alt="Rose" />);
    const img = screen.getByRole('img', { name: 'Rose' });
    fireEvent.error(img);
    expect(img).toHaveAttribute('data-default', 'true');
    expect(img.getAttribute('src')).not.toContain('broken');
  });
});
