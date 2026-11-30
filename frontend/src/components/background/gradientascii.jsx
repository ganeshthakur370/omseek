import { useEffect, useRef, useMemo } from 'react';
import './gradientascii.css';

const DEFAULT_CHARS = " =+xX0S8#@";
const DEFAULT_COLORS = ["#1e3fd8", "#f6f8ff", "#a5d8ff", "#38bdf8"];

export default function GradientASCII({
  colors = DEFAULT_COLORS,
  shape = "horizon",
  characters = DEFAULT_CHARS,
  cellSize = 18,
  density = 0.8,
  glyphOpacity = 0.85,
  glow = 0.2,
  depthOfField = 0,
  flicker = 0.2,
  softness = 0.5,
  scale = 1,
  flow = 0.5,
  speed = 1,
  gradientOpacity = 0.9,
  grain = 0.08,
  variation = 0,
  mouseInteraction = false,
  scrambleRadius = 0.1,
  clickEffect = "wave",
  intro = true,
  lightMode = false
}) {
  const canvasRef = useRef(null);
  const animationRef = useRef(null);
  const startTimeRef = useRef(performance.now());
  const introCompleteRef = useRef(false);
  const mouseRef = useRef({ x: 0.5, y: 0.5 });
  const clickRef = useRef({ x: 0, y: 0, time: 0, active: false });
  const cellSizeRef = useRef(cellSize);

  const cellSizeValue = useMemo(() => {
    if (typeof window !== 'undefined' && window.innerWidth < 640) {
      return 24;
    }
    return cellSize;
  }, [cellSize]);

  cellSizeRef.current = cellSizeValue;

  const charSet = characters.split('');
  const charCount = charSet.length;

  const getChar = (value) => {
    const index = Math.floor(value * (charCount - 1));
    return charSet[Math.max(0, Math.min(charCount - 1, index))];
  };

  const noise2D = (x, y) => {
    const n = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453;
    return n - Math.floor(n);
  };

  const fbm = (x, y, octaves = 4) => {
    let value = 0;
    let amplitude = 0.5;
    let frequency = 1;
    let max = 0;
    for (let i = 0; i < octaves; i++) {
      value += amplitude * noise2D(x * frequency, y * frequency);
      max += amplitude;
      amplitude *= 0.5;
      frequency *= 2;
    }
    return value / max;
  };

  const draw = (timestamp) => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const ctx = canvas.getContext('2d');
    const dpr = window.devicePixelRatio || 1;
    const width = canvas.clientWidth;
    const height = canvas.clientHeight;
    if (width <= 0 || height <= 0) {
      animationRef.current = requestAnimationFrame(draw);
      return;
    }

    if (canvas.width !== width * dpr || canvas.height !== height * dpr) {
      canvas.width = width * dpr;
      canvas.height = height * dpr;
    }

    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, width, height);

    const elapsed = (timestamp - startTimeRef.current) / 1000;
    const cols = Math.ceil(width / cellSizeRef.current);
    const rows = Math.ceil(height / cellSizeRef.current);

    const gradient = ctx.createLinearGradient(0, 0, width, height);
    colors.forEach((color, i) => {
      gradient.addColorStop(i / (colors.length - 1), color);
    });

    ctx.fillStyle = gradient;
    ctx.globalAlpha = gradientOpacity;
    ctx.fillRect(0, 0, width, height);

    ctx.font = `${cellSizeRef.current * 0.9}px monospace`;
    ctx.textAlign = 'center';
    ctx.textBaseline = 'middle';

    for (let y = 0; y < rows; y++) {
      for (let x = 0; x < cols; x++) {
        const px = x * cellSizeRef.current + cellSizeRef.current / 2;
        const py = y * cellSizeRef.current + cellSizeRef.current / 2;

        const nx = px / width;
        const ny = py / height;

        let value = 0;

        if (shape === 'horizon') {
          value = Math.sin(ny * Math.PI * 2 + elapsed * flow * speed) * 0.5 + 0.5;
          value += fbm(nx * 3, ny * 3 + elapsed * 0.1) * density;
        } else if (shape === 'circle') {
          const dx = nx - 0.5;
          const dy = ny - 0.5;
          const dist = Math.sqrt(dx * dx + dy * dy);
          value = Math.sin(dist * 20 - elapsed * flow * speed) * 0.5 + 0.5;
        } else if (shape === 'wave') {
          value = Math.sin(nx * 10 + ny * 5 + elapsed * flow * speed) * 0.5 + 0.5;
          value += fbm(nx * 2, ny * 2 + elapsed * 0.05) * density;
        }

        if (mouseInteraction) {
          const mx = mouseRef.current.x;
          const my = mouseRef.current.y;
          const dx = nx - mx;
          const dy = ny - my;
          const dist = Math.sqrt(dx * dx + dy * dy);
          const influence = Math.max(0, 1 - dist / scrambleRadius);
          value += influence * 0.3;
        }

        if (clickRef.current.active) {
          const cx = clickRef.current.x;
          const cy = clickRef.current.y;
          const dx = nx - cx;
          const dy = ny - cy;
          const dist = Math.sqrt(dx * dx + dy * dy);
          const timeSinceClick = (timestamp - clickRef.current.time) / 1000;
          const radius = timeSinceClick * 0.5;
          const influence = Math.max(0, 1 - dist / radius) * (1 - timeSinceClick / 2);
          if (clickEffect === 'wave') {
            value += influence * 0.5;
          } else if (clickEffect === 'pulse') {
            value = Math.max(value, influence * 0.8);
          }
          if (timeSinceClick > 2) {
            clickRef.current.active = false;
          }
        }

        value = Math.max(0, Math.min(1, value));

        if (flicker > 0) {
          value += (Math.random() - 0.5) * flicker * 0.1;
        }

        if (depthOfField > 0) {
          const centerDist = Math.sqrt((nx - 0.5) ** 2 + (ny - 0.5) ** 2);
          const blurFactor = centerDist * depthOfField;
          value = Math.max(0, value - blurFactor);
        }

        const char = getChar(value);
        const colorIndex = Math.floor(value * (colors.length - 1));
        const color = colors[Math.max(0, Math.min(colors.length - 1, colorIndex))];

        ctx.fillStyle = color;
        ctx.globalAlpha = glyphOpacity * (0.3 + value * 0.7);

        if (glow > 0 && value > 0.7) {
          ctx.shadowColor = color;
          ctx.shadowBlur = glow * 10 * value;
        } else {
          ctx.shadowBlur = 0;
        }

        ctx.fillText(char, px, py);

        if (grain > 0 && Math.random() < grain) {
          ctx.fillStyle = lightMode ? '#000' : '#fff';
          ctx.globalAlpha = 0.1;
          ctx.fillRect(px - cellSizeRef.current / 2, py - cellSizeRef.current / 2, cellSizeRef.current, cellSizeRef.current);
        }
      }
    }

    ctx.globalAlpha = 1;
    ctx.shadowBlur = 0;

    if (intro && !introCompleteRef.current) {
      const introProgress = Math.min(1, elapsed / 2);
      ctx.fillStyle = lightMode ? '#fff' : '#000';
      ctx.globalAlpha = 1 - introProgress;
      ctx.fillRect(0, 0, width, height);
      if (introProgress >= 1) {
        introCompleteRef.current = true;
      }
    }

    animationRef.current = requestAnimationFrame(draw);
  };

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;

    const handleMouseMove = (e) => {
      const rect = canvas.getBoundingClientRect();
      mouseRef.current.x = (e.clientX - rect.left) / rect.width;
      mouseRef.current.y = (e.clientY - rect.top) / rect.height;
    };

    const handleClick = (e) => {
      const rect = canvas.getBoundingClientRect();
      clickRef.current.x = (e.clientX - rect.left) / rect.width;
      clickRef.current.y = (e.clientY - rect.top) / rect.height;
      clickRef.current.time = performance.now();
      clickRef.current.active = true;
    };

    canvas.addEventListener('mousemove', handleMouseMove);
    canvas.addEventListener('click', handleClick);

    animationRef.current = requestAnimationFrame(draw);

    return () => {
      canvas.removeEventListener('mousemove', handleMouseMove);
      canvas.removeEventListener('click', handleClick);
      if (animationRef.current) {
        cancelAnimationFrame(animationRef.current);
      }
    };
  }, [colors, shape, characters, density, glyphOpacity, glow, depthOfField, flicker, softness, scale, flow, speed, gradientOpacity, grain, variation, mouseInteraction, scrambleRadius, clickEffect, intro, lightMode]);

  return (
    <canvas
      ref={canvasRef}
      className="gradient-ascii-canvas"
      style={{
        position: 'absolute',
        inset: 0,
        width: '100%',
        height: '100%',
        display: 'block'
      }}
      aria-hidden="true"
    />
  );
}