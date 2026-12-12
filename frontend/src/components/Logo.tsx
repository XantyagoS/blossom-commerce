import logoUrl from '../assets/blossom-logo.png';

export default function Logo({ className = '' }: { className?: string }) {
  return <img src={logoUrl} alt="Blossom" className={`logo ${className}`.trim()} />;
}
