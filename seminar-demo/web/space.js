/* Each axis carries a factor, or two adjacent binary factors for the 64-row model.
 * Orthographic projection keeps equal spaces equal. Draw far faces first and
 * re-emphasize the sampled cells to keep the interior legible on a projector.
 */
const scene = (() => {
  const canvas = $("#cube"),
    ctx = canvas.getContext("2d"),
    tip = $("#cubeTip");
  let az = 0.62,
    el = 0.54,
    frame = 0,
    down = null,
    hot = -1,
    spots = [],
    last = -1,
    focus = 0;
  let width = 0,
    height = 0,
    labelTop = 48,
    visible = true;
  const vertex = (x, y, z) => [x, y, z];
  const shape = [
    vertex(-1, -1, -1),
    vertex(1, -1, -1),
    vertex(1, 1, -1),
    vertex(-1, 1, -1),
    vertex(-1, -1, 1),
    vertex(1, -1, 1),
    vertex(1, 1, 1),
    vertex(-1, 1, 1),
  ];
  const skins = [
    { pt: [0, 1, 2, 3], n: [0, 0, -1], shade: 1 },
    { pt: [4, 5, 6, 7], n: [0, 0, 1], shade: 1 },
    { pt: [0, 3, 7, 4], n: [-1, 0, 0], shade: 2 },
    { pt: [1, 2, 6, 5], n: [1, 0, 0], shade: 2 },
    { pt: [3, 2, 6, 7], n: [0, 1, 0], shade: 0 },
  ];
  // Top, left face, right face, edge. The paper view uses dark metal for samples
  // and the ink view uses silver, so the selected gold block is distinct in both.
  const finishes = {
    paper: {
      plain: [["#ece9e0", "#dad8cf"], ["#c8c9c4", "#b5b9ba"], ["#e1e0d9", "#b9bcbc"], "#898d8c"],
      dim: [["#fffefa", "#ebeae4"], ["#dcdddd", "#c4c7c6"], ["#efefec", "#dadbd6"], "#a2a6a3"],
      sample: [["#d6dbdc", "#878f95"], ["#545e64", "#262d33"], ["#828f97", "#424c54"], "#313940"],
      active: [["#fff2b9", "#eab657"], ["#be842e", "#86500d"], ["#f7c767", "#cd8b2c"], "#895408"],
      hover: [["#f5ede0", "#d1ba9c"], ["#968165", "#67513a"], ["#ceba9c", "#9d8462"], "#7c6b58"],
      floor: "#626561", foil: "#976522", spot: "#93601b", bloom: "#d3a459",
      guide: "#875114", paper: "#fffefa", edge: "#aa773b", label: "#74430c", pin: "#354047",
    },
    ink: {
      plain: [["#6d7478", "#444d53"], ["#33393e", "#1b1f25"], ["#464d53", "#272b30"], "#a7acae"],
      dim: [["#51595e", "#333a3f"], ["#262b32", "#191c20"], ["#384046", "#22282d"], "#747c80"],
      sample: [["#fffefa", "#dfe5e7"], ["#99a5ab", "#606a72"], ["#d4dadd", "#929da3"], "#ebeff1"],
      active: [["#fff7d9", "#ffdc8d"], ["#dfa84d", "#a2691b"], ["#ffdb88", "#e4a34a"], "#ffe9ad"],
      hover: [["#fffaef", "#ebd9bd"], ["#b59b78", "#745935"], ["#e5d3b5", "#9b8059"], "#fff0d7"],
      floor: "#939a9f", foil: "#efc177", spot: "#e9d5ae", bloom: "#f6bf62",
      guide: "#f6cf8e", paper: "#28231e", edge: "#c3a060", label: "#ffe0a8", pin: "#53606b",
    },
  };
  let themes = finishes[document.documentElement.dataset.theme];
  const clamp = (x, lo, hi) => Math.max(lo, Math.min(hi, x));
  const path = (points) => {
    ctx.beginPath();
    ctx.moveTo(points[0][0], points[0][1]);
    for (const p of points.slice(1)) ctx.lineTo(p[0], p[1]);
    ctx.closePath();
  };
  function line(a, b, color, w = 1) {
    ctx.save();
    ctx.beginPath();
    ctx.moveTo(...a.slice(0, 2));
    ctx.lineTo(...b.slice(0, 2));
    ctx.lineWidth = w;
    ctx.strokeStyle = color;
    ctx.stroke();
    ctx.restore();
  }
  function size() {
    const bounds = canvas.getBoundingClientRect();
    width = bounds.width;
    height = bounds.height;
    if (!width || !height || !ctx) return;
    // The transparent canvas extends under the controls. Keep the 24px ID clear of both buttons.
    labelTop = Math.max(18, 19 - canvas.offsetTop);
    const dpr = Math.min(window.devicePixelRatio || 1, 2.5);
    canvas.width = Math.round(width * dpr);
    canvas.height = Math.round(height * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    draw();
  }
  function positions(r, n) {
    const side = n === 4 ? 2 : 1;
    return [0, 1, 2].map((i) => (n - 1) * 0.5 - parseInt(r.vector.slice(i * side, (i + 1) * side).join(""), 2));
  }
  function draw() {
    if (!ctx || !width || !height || !visible || canvas.hidden || lab.mi > 1) return;
    const n = lab.mi === 1 ? 4 : 2;
    const sinA = Math.sin(az),
      cosA = Math.cos(az),
      sinE = Math.sin(el),
      cosE = Math.cos(el);
    const a = Math.abs(sinA) + Math.abs(cosA);
    const scale = Math.min(
      (width * 0.86) / (n * Math.max(1.36, a)),
      (height * 0.91) / (n * Math.max(1.25, a * sinE + cosE)),
    );
    const cx = width * 0.5,
      cy = height * 0.49;
    const project = (x, y, z) => {
      const depth = x * sinA + z * cosA;
      return [cx + scale * (x * cosA - z * sinA), cy + scale * (depth * sinE - y * cosE), depth * cosE + y * sinE];
    };
    ctx.clearRect(0, 0, width, height);
    ctx.lineCap = "round";
    ctx.lineJoin = "round";
    const floor = -(n - 1) * 0.5 - 0.64;
    const shadow = ctx.createRadialGradient(cx, cy, 0, cx, cy, scale * n * 0.8);
    shadow.addColorStop(0, themes.spot + "22");
    shadow.addColorStop(1, themes.spot + "00");
    ctx.fillStyle = shadow;
    ctx.fillRect(0, 0, width, height);
    for (let i = -n; i <= n; i++) {
      const t = i,
        n2 = n * 0.85;
      const color = themes.floor + (i === 0 ? "37" : "1c");
      line(project(-n2, floor, t), project(n2, floor, t), color, 0.8);
      line(project(t, floor, -n2), project(t, floor, n2), color, 0.8);
    }
    // A restrained pair of gold ripples ties the rotating space to the slide's water motif.
    const surface = project(0, floor, 0);
    ctx.save();
    for (const r of [0.76, 0.85]) {
      const radius = n * scale * (r + focus * 0.04);
      const color = ctx.createLinearGradient(cx - radius, 0, cx + radius, 0);
      color.addColorStop(0, themes.foil + "75");
      color.addColorStop(0.45, themes.foil + "00");
      color.addColorStop(1, themes.foil + "99");
      ctx.strokeStyle = color;
      ctx.lineWidth = r === 0.76 ? 1 : 0.55;
      ctx.beginPath();
      ctx.ellipse(cx, surface[1], radius, radius * sinE * 0.32, 0, 0, Math.PI * 2);
      ctx.stroke();
    }
    ctx.restore();
    const model = data.models[lab.mi],
      rows = rowsOf(model);
    const active = lab.row.factors["全量编号"] || lab.row.id;
    const samples = new Map(samplesOf(model).map((r) => [r.factors["全量编号"], r.id]));
    const cells = rows
      .map((r, i) => {
        const pos = positions(r, n),
          center = project(...pos);
        return { i, r, pos, center, active: r.id === active, sample: samples.get(r.id) };
      })
      .sort((a, b) => a.center[2] - b.center[2]);
    const chosen = cells.find((c) => c.active);
    if (!chosen) return;
    const faces = skins.filter((s) => {
      const [x, y, z] = s.n;
      return (x * sinA + z * cosA) * cosE + y * sinE > 0.001;
    });
    const stamps = [];
    function paint(c, type, alpha = 1) {
      const selected = type === "active",
        lit = type === "sample" || selected || type === "hover";
      const palette = themes[type],
        extent = (lit ? 0.408 : 0.392) + (selected ? 0.046 * focus : 0);
      const points = shape.map((v) => project(...v.map((k, idx) => c.pos[idx] + k * extent)));
      const [x, y] = c.center;
      if (lit) {
        const rad = scale * (selected ? 1.4 : 1.05);
        let bloom = ctx.createRadialGradient(x, y, scale * 0.09, x, y, rad);
        bloom.addColorStop(0, selected ? themes.bloom + "91" : themes.spot + "24");
        bloom.addColorStop(1, themes.bloom + "00");
        ctx.fillStyle = bloom;
        ctx.fillRect(x - rad, y - rad, rad * 2, rad * 2);
      }
      const polygons = [];
      for (const face of faces) {
        const poly = face.pt.map((k) => points[k]);
        const bounds = poly.map((p) => p[1]);
        const grad = ctx.createLinearGradient(
          x - scale * 0.1,
          Math.min(...bounds),
          x + scale * 0.15,
          Math.max(...bounds),
        );
        grad.addColorStop(0, palette[face.shade][0]);
        grad.addColorStop(1, palette[face.shade][1]);
        path(poly);
        ctx.globalAlpha = alpha;
        ctx.fillStyle = grad;
        ctx.fill();
        ctx.lineWidth = lit ? 1.15 : 0.92;
        ctx.strokeStyle = palette[3];
        ctx.globalAlpha = lit ? 0.87 : alpha * 0.87;
        ctx.stroke();
        if (lit && scale > 36) {
          const mx = poly.reduce((s, p) => s + p[0], 0) / 4,
            my = poly.reduce((s, p) => s + p[1], 0) / 4;
          path(poly.map((p) => [mx + (p[0] - mx) * 0.855, my + (p[1] - my) * 0.855]));
          ctx.globalAlpha = 0.4;
          ctx.strokeStyle = "#fffdf8";
          ctx.lineWidth = 0.72;
          ctx.stroke();
        }
        polygons.push(poly);
        ctx.globalAlpha = 1;
      }
      if (lit) {
        const top = project(c.pos[0], c.pos[1] + extent, c.pos[2]);
        ctx.beginPath();
        ctx.ellipse(top[0], top[1], scale * 0.1, Math.max(0.7, scale * 0.1 * sinE), 0, 0, Math.PI * 2);
        ctx.fillStyle = selected ? "#86530f" : themes.pin;
        ctx.fill();
      }
      stamps.push({ id: c.i, r: c.r, polygons, center: c.center, sample: c.sample });
    }
    const sameAxis = (c) => c.pos.filter((v, i) => v === chosen.pos[i]).length >= 2;
    for (const c of cells) {
      if (c.active || c.sample || c.i === hot) continue;
      const near = c.center[2] > chosen.center[2] + 0.1;
      paint(c, sameAxis(c) ? "plain" : "dim", near ? 0.54 : 0.78);
    }
    for (const c of cells) if (c.sample && !c.active && c.i !== hot) paint(c, "sample", 0.97);
    paint(chosen, "active");
    if (hot !== -1 && hot !== chosen.i) {
      const c = cells.find((c) => c.i === hot);
      if (c) paint(c, "hover");
    }
    spots = stamps;
    // A fixed-length leader marks the chosen observation even when that cell is inside the cube.
    if (width > 250 && height > 190) {
      const [x, y] = chosen.center;
      const right = x > cx;
      const ty = clamp(y - scale * 0.75, labelTop, height - 21);
      const end = right ? width - 12 : 12,
        mid = end + (right ? -52 : 52);
      ctx.save();
      ctx.lineWidth = 1;
      ctx.strokeStyle = themes.guide;
      ctx.fillStyle = themes.guide;
      ctx.beginPath();
      ctx.moveTo(x, y - scale * 0.12);
      ctx.lineTo(x + (right ? 1 : -1) * Math.min(scale * 0.5, Math.abs(x - mid) / 2), ty);
      ctx.lineTo(mid, ty);
      ctx.stroke();
      ctx.beginPath();
      ctx.arc(x, y - scale * 0.12, 2.7, 0, Math.PI * 2);
      ctx.fill();
      ctx.font = "650 13px 'Geist Mono', Consolas, monospace";
      ctx.textAlign = right ? "right" : "left";
      ctx.textBaseline = "middle";
      ctx.fillStyle = themes.paper;
      ctx.beginPath();
      ctx.roundRect(right ? end - 52 : end, ty - 12, 52, 24, 6);
      ctx.fill();
      ctx.strokeStyle = themes.edge;
      ctx.stroke();
      ctx.fillStyle = themes.label;
      ctx.fillText(chosen.r.id, right ? end - 12 : end + 12, ty + 0.2);
      ctx.restore();
    }
  }
  function pick(e) {
    if (!ctx || !spots.length) return null;
    const box = canvas.getBoundingClientRect();
    const x = e.clientX - box.left,
      y = e.clientY - box.top;
    for (let i = spots.length - 1; i >= 0; i--) {
      const s = spots[i];
      if (
        s.polygons.some((ps) => {
          let inside = false;
          for (let j = 0, k = ps.length - 1; j < ps.length; k = j++) {
            let [ax, ay] = ps[j],
              [bx, by] = ps[k];
            if (ay > y !== by > y && x < ((bx - ax) * (y - ay)) / (by - ay) + ax) inside = !inside;
          }
          return inside;
        })
      )
        return s;
    }
    return null;
  }
  function hide() {
    tip.hidden = true;
    hot = -1;
    draw();
  }
  function update() {
    cancelAnimationFrame(frame);
    hot = -1;
    tip.hidden = true;
    if (!ctx || canvas.hidden || !visible) return;
    const i = lab.row.id;
    if (last === i || reduced.matches || !width) {
      focus = 0;
      size();
      last = i;
      return;
    }
    last = i;
    const start = performance.now(),
      before = az;
    size();
    const p = positions(lab.row, lab.mi === 1 ? 4 : 2);
    let change = Math.atan2(p[0], p[2]) - before;
    change = Math.atan2(Math.sin(change), Math.cos(change));
    change = clamp(change * 0.3, -0.72, 0.72);
    if (down || canvas.matches(":focus-visible")) change = 0;
    function ripple(t) {
      const f = clamp((t - start) / 460, 0, 1);
      if (down) {
        focus = 0;
        return;
      }
      az = before + change * (1 - Math.pow(1 - f, 4));
      focus = Math.sin(f * Math.PI) * (1 - f) * 2;
      draw();
      if (f < 1) frame = requestAnimationFrame(ripple);
    }
    frame = requestAnimationFrame(ripple);
  }
  canvas.addEventListener("pointerdown", (e) => {
    if (e.button !== 0) return;
    down = { x: e.clientX, y: e.clientY, az, el, drag: false };
    canvas.setPointerCapture(e.pointerId);
    hide();
    canvas.classList.add("moving");
  });
  canvas.addEventListener("pointermove", (e) => {
    if (down) {
      const dx = e.clientX - down.x,
        dy = e.clientY - down.y;
      if (Math.hypot(dx, dy) > 4) down.drag = true;
      if (down.drag) {
        az = down.az + dx * 0.009;
        el = clamp(down.el + dy * 0.006, 0.14, 1.21);
        draw();
      }
      return;
    }
    if (e.pointerType === "touch") return;
    const cell = pick(e);
    if (!cell) {
      if (hot !== -1) hide();
      return;
    }
    if (hot !== cell.id) {
      hot = cell.id;
      draw();
    }
    const rect = canvas.getBoundingClientRect();
    tip.textContent = cell.r.id + (cell.sample ? " · " + cell.sample : "") + "　" + cell.r.actual;
    tip.hidden = false;
    tip.style.left = clamp(e.clientX - rect.left + 12, 4, Math.max(4, width - tip.offsetWidth - 4)) + "px";
    tip.style.top =
      clamp(
        e.clientY - rect.top + canvas.offsetTop - tip.offsetHeight - 8,
        5,
        canvas.parentElement.clientHeight - tip.offsetHeight - 5,
      ) + "px";
  });
  canvas.addEventListener("pointerup", (e) => {
    const click = down && !down.drag;
    down = null;
    canvas.classList.remove("moving");
    const cell = pick(e);
    hide();
    if (click && cell) choose(cell.r.id);
  });
  canvas.addEventListener("pointercancel", () => {
    down = null;
    canvas.classList.remove("moving");
    hide();
  });
  canvas.addEventListener("pointerleave", () => {
    if (!down) hide();
  });
  canvas.addEventListener("keydown", (e) => {
    if (["ArrowLeft", "ArrowRight", "ArrowUp", "ArrowDown", "Enter", "Home"].includes(e.key)) {
      e.preventDefault();
      e.stopPropagation();
      if (e.key === "Enter") return openRecord(lab.row.id);
      if (e.key === "Home") {
        cancelAnimationFrame(frame);
        focus = 0;
        az = 0.62;
        el = 0.54;
        draw();
        return;
      }
      if (e.key === "ArrowUp" || e.key === "ArrowDown") {
        az += e.key === "ArrowUp" ? 0.25 : -0.25;
        draw();
        return;
      }
      const list = rowsOf(data.models[lab.mi]);
      const index = list.findIndex((r) => sameVector(r.vector, lab.row.vector));
      choose(list[(list.length + index + (e.key === "ArrowLeft" ? -1 : 1)) % list.length].id);
    }
  });
  new ResizeObserver(() => {
    if (visible) size();
  }).observe(canvas);
  return {
    available: !!ctx,
    recolor(theme) {
      themes = finishes[theme];
      draw();
    },
    update,
    reset() {
      az = 0.62;
      el = 0.54;
      update();
    },
    setVisible(v) {
      visible = v;
      if (v) requestAnimationFrame(size);
      else {
        cancelAnimationFrame(frame);
        tip.hidden = true;
      }
    },
  };
})();
