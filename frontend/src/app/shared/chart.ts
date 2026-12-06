import { Component, ElementRef, OnDestroy, effect, input, viewChild } from '@angular/core';
import { Chart, registerables } from 'chart.js';

import { labelOf } from '../core/models';

Chart.register(...registerables);

const STATUS_COLORS: Record<string, string> = {
  SUBMITTED: '#64748B', IN_REVIEW: '#2563EB', INTERVIEW: '#9333EA', ACCEPTED: '#16A34A', REJECTED: '#DC2626',
  WITHDRAWN: '#F59E0B', ADMIN: '#0F172A', RECRUITER: '#2563EB', CANDIDATE: '#16A34A',
};

/** Thin Chart.js wrapper fed with the backend chart points. */
@Component({
  selector: 'app-chart',
  template: `<div class="chart-box"><canvas #canvas [attr.aria-label]="label()" role="img"></canvas></div>`,
})
export class ChartView implements OnDestroy {
  readonly type = input<'bar' | 'doughnut' | 'line'>('bar');
  readonly label = input('');
  readonly points = input.required<{ label: string; value: number }[]>();
  private readonly canvas = viewChild.required<ElementRef<HTMLCanvasElement>>('canvas');
  private chart?: Chart;

  constructor() {
    effect(() => {
      const points = this.points();
      this.chart?.destroy();
      const colors = points.map((p) => STATUS_COLORS[p.label] ?? '#2563EB');
      this.chart = new Chart(this.canvas().nativeElement, {
        type: this.type(),
        data: {
          labels: points.map((p) => (/^\d{4}-\d{2}$/.test(p.label) ? p.label : labelOf(p.label))),
          datasets: [{ label: this.label(), data: points.map((p) => p.value), backgroundColor: colors, borderRadius: 4 }],
        },
        options: {
          responsive: true,
          maintainAspectRatio: false,
          plugins: { legend: { display: this.type() === 'doughnut', position: 'bottom' } },
          scales: this.type() === 'doughnut' ? {} : { y: { beginAtZero: true, ticks: { precision: 0 } } },
        },
      });
    });
  }

  ngOnDestroy(): void {
    this.chart?.destroy();
  }
}
