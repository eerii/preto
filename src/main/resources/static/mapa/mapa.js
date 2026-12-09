(() => {
  const svg = document.getElementById('plano');
  const panel = document.getElementById('panel');
  const estado = document.getElementById('estado');
  const acceso = document.getElementById('acceso');
  const campoCodigo = document.getElementById('codigo');
  const caixaVersion = document.getElementById('version');
  const norma = document.getElementById('norma');
  const ALTO = { v1: 1100, v2: 11000 };
  const RADIO = { v1: 500, v2: 5000 };
  const COR = { CUMPRE: '#3f7a2e', NON_CUMPRE: '#c63b20', PENDENTE: '#d79b0b' };
  let codigo = null;
  let xestion = false;
  let comunidade = null;
  let plano = null;
  let version = 'v1';
  let cargando = false;
  const NS = 'http://www.w3.org/2000/svg';

  const api = async (ruta, opciones = {}) => {
    const resposta = await fetch(ruta, {
      ...opciones,
      headers: {
        ...(opciones.body ? { 'Content-Type': 'application/json' } : {}),
        ...(codigo ? { Authorization: `Codigo ${codigo}` } : {}),
        ...(opciones.headers || {})
      }
    });
    const corpo = resposta.status === 204 ? null : await resposta.json().catch(() => null);
    if (!resposta.ok) throw Object.assign(new Error(corpo?.detail || resposta.statusText),
      { status: resposta.status, corpo });
    return corpo;
  };

  const el = (nome, atributos = {}) => {
    const nodo = document.createElementNS(NS, nome);
    for (const [clave, valor] of Object.entries(atributos)) {
      nodo.setAttribute(clave, valor);
    }
    return nodo;
  };

  const path = (aneis) => aneis.map((anel) => anel.map((p, i) =>
    `${i === 0 ? 'M' : 'L'}${p.x} ${-p.y}`).join(' ') + ' Z').join(' ');

  const centroide = (edificio) => {
    const anel = edificio?.aneis?.[0];
    if (!anel || !anel.length) {
      return { x: edificio?.utmX ?? 0, y: edificio?.utmY ?? 0 };
    }
    let area = 0;
    let x = 0;
    let y = 0;
    for (let i = 0; i < anel.length; i++) {
      const a = anel[i];
      const b = anel[(i + 1) % anel.length];
      const cruz = a.x * b.y - b.x * a.y;
      area += cruz;
      x += (a.x + b.x) * cruz;
      y += (a.y + b.y) * cruz;
    }
    area /= 2;
    if (Math.abs(area) < 1e-6) {
      return { x: anel[0].x, y: anel[0].y };
    }
    return { x: x / (6 * area), y: y / (6 * area) };
  };

  const entrar = async (valor) => {
    const codigoLimpo = (valor || '').trim();
    if (!codigoLimpo) throw new Error('Escribe un código ou engade ?codigo= na URL.');
    const sesion = await fetch('/codigos/sesion', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ codigo: codigoLimpo })
    });
    if (!sesion.ok) throw new Error('Ese código non vale. Comproba que está completo e sen espazos.');
    const datos = await sesion.json();
    codigo = codigoLimpo;
    xestion = datos.capacidade === 'XESTION';
    const comunidades = await api('/comunidades?size=1');
    comunidade = comunidades?._embedded?.comunidades?.[0];
    if (!comunidade) {
      throw new Error('Ese código é dun punto de subministro. O mapa precisa un código de '
        + 'xestión ou de consulta da comunidade.');
    }
    campoCodigo.value = codigo;
    await cargar();
    campoCodigo.disabled = true;
    acceso.querySelector('button').disabled = true;
    caixaVersion.hidden = false;
    estado.textContent = xestion ? 'Xestión' : 'Consulta';
    if (!xestion) amosarActividade().catch(amosarErro);
  };

  const cargar = async () => {
    plano = await api(`/comunidades/${comunidade.id}/plano`, {
      headers: { 'API-Version': version }
    });
    render();
  };

  const render = () => {
    const altoPx = svg.clientHeight || 1;
    const anchoPx = svg.clientWidth || 1;
    const alto = ALTO[version];
    const ancho = alto * anchoPx / altoPx;
    const px = (metros) => metros * alto / altoPx;
    const centro = centroide(plano.instalacion);
    const cx = centro.x;
    const cy = -centro.y;
    svg.replaceChildren();
    svg.setAttribute('viewBox', `${cx - ancho / 2} ${cy - alto / 2} ${ancho} ${alto}`);
    svg.setAttribute('preserveAspectRatio', 'xMidYMid meet');
    const x0 = cx - ancho / 2;
    const x1 = cx + ancho / 2;
    const y0 = cy - alto / 2;
    const y1 = cy + alto / 2;

    const paso = version === 'v1' ? 100 : 500;
    const reixa = el('g', { stroke: '#e9e0cf', 'stroke-width': px(1) });
    for (let x = Math.ceil(x0 / paso) * paso; x <= x1; x += paso) {
      reixa.appendChild(el('line', { x1: x, y1: y0, x2: x, y2: y1 }));
    }
    for (let y = Math.ceil(y0 / paso) * paso; y <= y1; y += paso) {
      reixa.appendChild(el('line', { x1: x0, y1: y, x2: x1, y2: y }));
    }
    svg.appendChild(reixa);

    if (version === 'v1' && plano.fondo?.length) {
      const defs = el('defs');
      const gradiente = el('linearGradient', { id: 'fondo-fade', gradientUnits: 'userSpaceOnUse',
        x1: cx - 900, y1: 0, x2: cx + 900, y2: 0 });
      gradiente.appendChild(el('stop', { offset: '0', 'stop-color': '#fff',
        'stop-opacity': '0' }));
      gradiente.appendChild(el('stop', { offset: '0.09', 'stop-color': '#fff',
        'stop-opacity': '1' }));
      gradiente.appendChild(el('stop', { offset: '0.91', 'stop-color': '#fff',
        'stop-opacity': '1' }));
      gradiente.appendChild(el('stop', { offset: '1', 'stop-color': '#fff',
        'stop-opacity': '0' }));
      const mascara = el('mask', { id: 'fondo-mascara', maskUnits: 'userSpaceOnUse',
        x: cx - 900, y: cy - 600, width: 1800, height: 1200 });
      mascara.appendChild(el('rect', { x: cx - 900, y: cy - 600, width: 1800, height: 1200,
        fill: 'url(#fondo-fade)' }));
      defs.appendChild(gradiente);
      defs.appendChild(mascara);
      svg.appendChild(defs);
      const fondo = el('g', { class: 'fondo', mask: 'url(#fondo-mascara)' });
      for (const edificio of plano.fondo) {
        fondo.appendChild(el('path', { d: path(edificio), 'fill-rule': 'evenodd' }));
      }
      svg.appendChild(fondo);
    }

    for (const metros of [RADIO.v1, RADIO.v2]) {
      const trazo = metros === RADIO.v1 ? [8, 6] : [14, 10];
      svg.appendChild(el('circle', { cx, cy, r: metros, fill: 'none', stroke: '#1f3c88',
        'stroke-width': px(1.5),
        'stroke-dasharray': `${px(trazo[0])} ${px(trazo[1])}` }));
      if (metros === RADIO[version]) {
        const etiqueta = el('text', { x: cx, y: cy - metros - px(7),
          'text-anchor': 'middle', 'font-size': px(11) });
        etiqueta.textContent = `${metros} m`;
        svg.appendChild(etiqueta);
      }
    }

    for (const lugar of plano.lugares || []) {
      const texto = el('text', { x: lugar.centroide.x, y: -lugar.centroide.y - px(5),
        'text-anchor': 'middle', 'font-size': px(11) });
      texto.textContent = lugar.nome;
      svg.appendChild(texto);
    }

    if (version === 'v1' && plano.instalacion.aneis?.length) {
      svg.appendChild(el('path', { d: path(plano.instalacion.aneis), class: 'anel instalacion',
        'stroke-width': px(3), 'fill-rule': 'evenodd' }));
    }
    if (version === 'v2') {
      svg.appendChild(el('circle', { cx, cy, r: px(9), fill: 'none', stroke: '#1f3c88',
        'stroke-width': px(1.2), opacity: '.4' }));
    }
    if (version === 'v1') {
      svg.appendChild(el('circle', { cx, cy, r: px(4), fill: '#1f3c88',
        stroke: '#fffdf7', 'stroke-width': px(1.4) }));
    } else {
      svg.appendChild(el('rect', { x: cx - px(4.5), y: cy - px(4.5), width: px(9),
        height: px(9), fill: '#1f3c88', stroke: '#fffdf7', 'stroke-width': px(1.4) }));
    }

    for (const punto of plano.puntos) {
      const x = punto.centroide.x;
      const y = -punto.centroide.y;
      const cor = COR[punto.veredicto] || COR.PENDENTE;
      const grupo = el('g', { class: 'punto', tabindex: '0', role: 'button',
        'aria-label': punto.rc || punto.cups });
      if (version === 'v1' && punto.aneis?.length) {
        grupo.appendChild(el('path', { d: path(punto.aneis), class: 'anel',
          stroke: cor, 'stroke-width': px(1.5), 'fill-rule': 'evenodd',
          fill: punto.autoconsumoMedioWhDia ? `${cor}22` : 'none' }));
      }
      grupo.appendChild(el('circle', { cx: x, cy: y, r: px(version === 'v1' ? 2.8 : 4.5),
        fill: cor, stroke: '#fffdf7', 'stroke-width': px(1.2) }));
      grupo.appendChild(el('circle', { cx: x, cy: y, r: px(11), fill: 'transparent' }));
      grupo.addEventListener('click', (evento) => {
        evento.stopPropagation();
        validarPunto(punto).catch(amosarErro);
      });
      grupo.addEventListener('keydown', (evento) => {
        if (evento.key === 'Enter') validarPunto(punto).catch(amosarErro);
      });
      grupo.addEventListener('mouseenter', (evento) => amosarTooltip(evento, punto));
      grupo.addEventListener('mouseleave', ocultarTooltip);
      svg.appendChild(grupo);
    }

    const metros = version === 'v1' ? 100 : 1000;
    const escala = svg.appendChild(el('g', { stroke: '#14100c', fill: '#14100c' }));
    const ex = x0 + px(20);
    const ey = y1 - px(18);
    escala.appendChild(el('line', { x1: ex, y1: ey, x2: ex + metros, y2: ey,
      'stroke-width': px(2.5) }));
    const etiqueta = el('text', { x: ex, y: ey - px(6), 'font-size': px(11) });
    etiqueta.textContent = `${metros} m`;
    escala.appendChild(etiqueta);
  };

  const utmDoEvento = (evento) => {
    const punto = svg.createSVGPoint();
    punto.x = evento.clientX;
    punto.y = evento.clientY;
    const local = punto.matrixTransform(svg.getScreenCTM().inverse());
    return { x: Math.round(local.x), y: Math.round(-local.y) };
  };

  svg.addEventListener('click', async (evento) => {
    if (!plano || !xestion || cargando) return;
    cargando = true;
    const utm = utmDoEvento(evento);
    const marcador = el('circle', { cx: utm.x, cy: -utm.y, r: 6, class: 'marcador' });
    svg.appendChild(marcador);
    try {
      const edificio = await api(`/comunidades/${comunidade.id}/edificio?utmX=${utm.x}&utmY=${utm.y}`);
      marcador.remove();
      amosarEdificio(edificio, utm);
    } catch (erro) {
      marcador.remove();
      amosarErro(erro);
    } finally {
      cargando = false;
    }
  });

  const validarPunto = async (punto) => {
    if (!punto.cups) {
      amosarErro(new Error('O código de consulta non ve os CUPS. Entra co código de xestión para validar.'));
      return;
    }
    panel.hidden = false;
    panel.textContent = `Validando ${punto.cups}...`;
    const validacion = await api(`/puntos-subministro/${punto.cups}/validacions`, {
      method: 'POST',
      headers: { 'Idempotency-Key': crypto.randomUUID(), 'API-Version': version },
      body: '{}'
    });
    panel.textContent = `${punto.cups}: ${validacion.veredicto}, vía ${validacion.viaAplicada
      || 'ningunha'}, ${validacion.distanciaMetros ?? '?'} m`;
    await cargar();
  };

  const amosarEdificio = (edificio, utm) => {
    panel.hidden = false;
    panel.replaceChildren();
    const titulo = document.createElement('h2');
    titulo.textContent = edificio.rc;
    panel.appendChild(titulo);
    const datos = document.createElement('p');
    datos.textContent = `Distancia ao bordo: ${edificio.distanciaMetros} m`;
    panel.appendChild(datos);
    if (edificio.xaReclamado) return;
    const boton = document.createElement('button');
    boton.textContent = 'Dar de alta';
    boton.addEventListener('click', async () => {
      const cups = prompt('CUPS de 22 caracteres');
      if (!cups) return;
      try {
        await api('/puntos-subministro', {
          method: 'POST',
          headers: { 'Idempotency-Key': crypto.randomUUID() },
          body: JSON.stringify({ comunidadeId: comunidade.id, cups, utmX: utm.x, utmY: utm.y })
        });
        panel.hidden = true;
        await cargar();
      } catch (erro) { amosarErro(erro); }
    });
    panel.appendChild(boton);
  };

  const amosarActividade = async () => {
    const actividades = await api(`/publico/${encodeURIComponent(codigo)}/actividade`);
    panel.hidden = false;
    panel.replaceChildren();
    const titulo = document.createElement('h2');
    titulo.textContent = 'Actividade da comunidade';
    panel.appendChild(titulo);
    if (!actividades.length) {
      const baleiro = document.createElement('p');
      baleiro.textContent = 'Sen movementos rexistrados.';
      panel.appendChild(baleiro);
      return;
    }
    const lista = document.createElement('ul');
    for (const actividade of actividades) {
      const li = document.createElement('li');
      li.textContent = `${actividade.tipo}: ${actividade.detalle}`;
      lista.appendChild(li);
    }
    panel.appendChild(lista);
  };

  const amosarTooltip = (evento, punto) => {
    let tooltip = document.getElementById('tooltip');
    if (!tooltip) {
      tooltip = document.createElement('div');
      tooltip.id = 'tooltip';
      tooltip.className = 'panel';
      document.body.appendChild(tooltip);
    }
    tooltip.innerHTML = `<strong>${punto.rc || 'Sen referencia'}</strong><br>${punto.distanciaMetros} m ·
      ${punto.estado} · ${(punto.beta / 10000).toFixed(2)}%<br>
      ${punto.consumoMedioWhDia} Wh/día · ${punto.autoconsumoMedioWhDia} Wh/día`;
    tooltip.style.left = `${evento.clientX + 12}px`;
    tooltip.style.top = `${evento.clientY + 12}px`;
    tooltip.hidden = false;
  };

  const ocultarTooltip = () => {
    const tooltip = document.getElementById('tooltip');
    if (tooltip) tooltip.hidden = true;
  };

  const amosarErro = (erro) => {
    const detalle = erro.corpo?.detail || erro.message;
    estado.textContent = detalle;
    panel.hidden = false;
    panel.textContent = detalle;
  };

  acceso.addEventListener('submit', (evento) => {
    evento.preventDefault();
    estado.textContent = 'Comprobando o código...';
    entrar(campoCodigo.value).catch(amosarErro);
  });

  norma.addEventListener('change', () => {
    version = norma.value;
    if (plano) render();
  });

  let temporizador = null;
  window.addEventListener('resize', () => {
    clearTimeout(temporizador);
    temporizador = setTimeout(() => {
      if (plano) render();
    }, 120);
  });

  document.addEventListener('keydown', (evento) => {
    if (evento.key === 'Escape') {
      panel.hidden = true;
      ocultarTooltip();
    }
  });

  const daUrl = new URLSearchParams(location.search).get('codigo');
  if (daUrl) {
    estado.textContent = 'Comprobando o código da URL...';
    entrar(daUrl).catch(amosarErro);
  } else {
    estado.textContent = 'Escribe o código de acceso ou engade ?codigo= na URL.';
  }
})();
