// SEA Extension API 1. No DOM, filesystem, credentials or host callbacks.
const sea = Object.freeze({
  clamp: (n, low, high) => Math.min(high, Math.max(low, n)),
  lerp: (a, b, t) => a + (b - a) * t,
  smooth: t => t * t * (3 - 2 * t),
  bezier: (a,b,c,d,t) => (1-t)**3*a + 3*(1-t)**2*t*b + 3*(1-t)*t*t*c + t**3*d,
  rgb: (r,g,b) => '#' + [r,g,b].map(n =>
    sea.clamp(Math.round(n),0,255).toString(16).padStart(2,'0')).join(''),
  rotate: (x,y,deg) => {
    const a = Math.PI * deg / 180;
    return [Math.round(x*Math.cos(a)-y*Math.sin(a)),Math.round(x*Math.sin(a)+y*Math.cos(a))];
  },
  slices: (cue,count) => {
    if (!Number.isInteger(count) || count < 1 || count > 300 ||
        cue.endMs-cue.startMs < count*10) throw Error("Invalid slice count");
    const time = i => Math.round(sea.lerp(cue.startMs,cue.endMs,i/count));
    return Array.from({length:count},(_,i) => ({
      source:cue.index, startMs:time(i), endMs:time(i+1), t:i/count, next:(i+1)/count
    }));
  }
});
