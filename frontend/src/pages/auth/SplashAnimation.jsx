import './splash-animation.css';

export default function SplashAnimation() {
  return (
    <div className="shader-frame" aria-label="OMSeek loading animation">
      <div className="splash-orbit splash-orbit-one" />
      <div className="splash-orbit splash-orbit-two" />
      <div className="splash-core">OM</div>
    </div>
  );
}
