import { CSSProperties, useMemo } from 'react';
import { useTheme } from './ThemeContext';

export interface ChartThemeConfig {
  gridStroke: string;
  axisStroke: string;
  tickStyle: { fill: string; fontSize: number };
  tooltipContentStyle: CSSProperties;
  tooltipLabelStyle: CSSProperties;
  tooltipItemStyle: CSSProperties;
  legendStyle: CSSProperties;
  series: {
    primary: string;
    info: string;
    success: string;
    danger: string;
    warning: string;
    areaFill: string;
  };
}

function readToken(styles: CSSStyleDeclaration | null, name: string, fallback: string): string {
  if (!styles) return fallback;
  const value = styles.getPropertyValue(name).trim();
  return value || fallback;
}

export function useChartTheme(): ChartThemeConfig {
  const { resolvedTheme } = useTheme();

  return useMemo(() => {
    const isDark = resolvedTheme === 'dark';
    const styles =
      typeof window !== 'undefined' ? window.getComputedStyle(document.documentElement) : null;

    const primary = readToken(styles, '--md-chart-1', isDark ? '#2dd4bf' : '#0f766e');
    const info = readToken(styles, '--md-chart-2', isDark ? '#38bdf8' : '#0369a1');
    const success = readToken(styles, '--md-chart-3', isDark ? '#4ade80' : '#15803d');
    const danger = readToken(styles, '--md-chart-4', isDark ? '#f87171' : '#b91c1c');
    const warning = readToken(styles, '--md-chart-5', isDark ? '#fbbf24' : '#b45309');
    const areaFill = readToken(
      styles,
      '--md-chart-area-fill',
      isDark ? 'rgba(45, 212, 191, 0.22)' : 'rgba(15, 118, 110, 0.16)'
    );
    const gridStroke = readToken(styles, '--md-chart-grid', isDark ? '#263449' : '#dce4ec');
    const axisStroke = readToken(styles, '--md-chart-axis', isDark ? '#94a3b8' : '#475569');
    const tooltipBg = readToken(styles, '--md-chart-tooltip-bg', isDark ? '#131c2e' : '#ffffff');
    const tooltipBorder = readToken(
      styles,
      '--md-chart-tooltip-border',
      isDark ? '#334155' : '#cbd5e1'
    );
    const textPrimary = readToken(styles, '--md-text-primary', isDark ? '#f1f5f9' : '#0f172a');

    return {
      gridStroke,
      axisStroke,
      tickStyle: { fill: axisStroke, fontSize: 12 },
      tooltipContentStyle: {
        backgroundColor: tooltipBg,
        borderColor: tooltipBorder,
        borderRadius: '0.625rem',
        color: textPrimary,
        boxShadow: 'var(--md-shadow-md)',
      },
      tooltipLabelStyle: { color: textPrimary, fontWeight: 600, marginBottom: '0.25rem' },
      tooltipItemStyle: { color: textPrimary },
      legendStyle: { color: axisStroke, fontSize: '0.8125rem' },
      series: {
        primary,
        info,
        success,
        danger,
        warning,
        areaFill,
      },
    };
  }, [resolvedTheme]);
}
