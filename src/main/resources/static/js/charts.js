window.FinCharts = (() => {
    const PALETTE = ['#0f766e', '#2563eb', '#f59e0b', '#ec4899', '#8b5cf6', '#10b981', '#64748b'];

    function drawCategoryBars(canvas, categoryMap) {
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        const w = canvas.width;
        const h = canvas.height;
        ctx.clearRect(0, 0, w, h);

        const entries = Object.entries(categoryMap || {});
        if (entries.length === 0) {
            drawEmpty(ctx, w, h, 'No spending data yet');
            return;
        }

        const maxVal = Math.max(...entries.map(([, v]) => Number(v || 0)), 100);
        const padLeft = 105;
        const padRight = 65;
        const rowH = Math.floor((h - 24) / entries.length);

        ctx.font = '12px sans-serif';
        entries.forEach(([label, rawVal], idx) => {
            const val = Number(rawVal || 0);
            const y = 14 + idx * rowH;
            const barMaxW = w - padLeft - padRight;
            const barW = Math.max(2, (val / maxVal) * barMaxW);

            ctx.fillStyle = '#334155';
            ctx.textAlign = 'right';
            ctx.fillText(label, padLeft - 10, y + 15);

            ctx.fillStyle = '#e2e8f0';
            ctx.fillRect(padLeft, y + 4, barMaxW, 14);

            ctx.fillStyle = PALETTE[idx % PALETTE.length];
            ctx.fillRect(padLeft, y + 4, barW, 14);

            ctx.fillStyle = '#0f172a';
            ctx.textAlign = 'left';
            ctx.fillText('₹' + val.toFixed(0), padLeft + barMaxW + 8, y + 15);
        });
    }

    function drawTrendChart(canvas, trendPoints) {
        if (!canvas) return;
        const ctx = canvas.getContext('2d');
        const w = canvas.width;
        const h = canvas.height;
        ctx.clearRect(0, 0, w, h);

        if (!trendPoints || trendPoints.length === 0) {
            drawEmpty(ctx, w, h, 'No 7-day trend data');
            return;
        }

        const maxVal = Math.max(
            ...trendPoints.flatMap(p => [Number(p.spend || 0), Number(p.saved || 0)]),
            100
        );
        const padL = 48;
        const padB = 34;
        const padT = 26;
        const plotW = w - padL - 18;
        const plotH = h - padT - padB;
        const groupW = plotW / trendPoints.length;

        ctx.strokeStyle = '#e2e8f0';
        ctx.beginPath();
        ctx.moveTo(padL, padT);
        ctx.lineTo(padL, padT + plotH);
        ctx.lineTo(padL + plotW, padT + plotH);
        ctx.stroke();

        // Legend
        ctx.font = '11px sans-serif';
        ctx.fillStyle = '#2563eb';
        ctx.fillRect(padL, 8, 10, 10);
        ctx.fillStyle = '#334155';
        ctx.fillText('Spend', padL + 14, 17);
        ctx.fillStyle = '#0f766e';
        ctx.fillRect(padL + 68, 8, 10, 10);
        ctx.fillStyle = '#334155';
        ctx.fillText('Saved', padL + 82, 17);

        trendPoints.forEach((pt, idx) => {
            const x = padL + idx * groupW + groupW * 0.18;
            const bw = Math.max(8, groupW * 0.28);

            const spendH = (Number(pt.spend || 0) / maxVal) * plotH;
            ctx.fillStyle = '#2563eb';
            ctx.fillRect(x, padT + plotH - spendH, bw, spendH);

            const savedH = (Number(pt.saved || 0) / maxVal) * plotH;
            ctx.fillStyle = '#0f766e';
            ctx.fillRect(x + bw + 3, padT + plotH - savedH, bw, savedH);

            ctx.fillStyle = '#64748b';
            ctx.font = '10px sans-serif';
            ctx.textAlign = 'center';
            ctx.fillText(String(pt.date).slice(5), x + bw, padT + plotH + 15);
        });
    }

    function drawEmpty(ctx, w, h, msg) {
        ctx.fillStyle = '#64748b';
        ctx.font = '13px sans-serif';
        ctx.textAlign = 'center';
        ctx.fillText(msg, w / 2, h / 2);
    }

    return { drawCategoryBars, drawTrendChart };
})();

