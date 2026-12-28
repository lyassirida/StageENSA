import { createTheme, Button, Card, Drawer, Modal, Table, type MantineColorsTuple } from '@mantine/core';

// Graphite Indigo: charcoal grays + Indigo (#6366F1). Index 5 carries #6366F1.
const marine: MantineColorsTuple = [
  '#eef2ff', '#e0e7ff', '#c7d2fe', '#a5b4fc', '#818cf8', '#6366f1', '#4f46e5', '#4338ca', '#3730a3', '#312e81', '#1e1b4b',
];
// Legacy slate scale (kept for colour="slate" usages).
const slate: MantineColorsTuple = [
  '#eef3f7', '#dde6ee', '#c6d6e3', '#adc2d4', '#96b1c8', '#7fa3c0', '#6d8faa', '#5b7b95', '#4a6780', '#33566e', '#24394a',
];
// Neutral graphite grays that follow the Volt palette.
const night: MantineColorsTuple = [
  '#f2f2f3', '#dcdce0', '#bdbdc4', '#9a9aa6', '#6f7076', '#4a4b50', '#3a3b40', '#2b2c31', '#1e1f23', '#151619', '#101114',
];

const SANS = "'Manrope Variable', 'Geist Variable', system-ui, sans-serif";


export const theme = createTheme({
  primaryColor: 'marine',
  primaryShade: { light: 6, dark: 5 },
  colors: { marine, slate, night },
  fontSizes: { xs: '12px', sm: '13.5px', md: '14.5px', lg: '16px', xl: '18px' },
  fontFamily: SANS,
  headings: { fontFamily: SANS, fontWeight: '800', sizes: { h1: { fontSize: '32px', fontWeight: '800', lineHeight: '1.15' }, h2: { fontSize: '23px', lineHeight: '1.2' }, h3: { fontSize: '18px', lineHeight: '1.25' } } },
  defaultRadius: 8,
  cursorType: 'pointer',
  components: {
    Card: Card.extend({ defaultProps: { radius: 10, padding: 22 }, classNames: { root: 'glass' } }),
    Table: Table.extend({ defaultProps: { verticalSpacing: 'md', horizontalSpacing: 'md' } }),
    Modal: Modal.extend({ defaultProps: { centered: true, radius: 12, overlayProps: { backgroundOpacity: 0.65, blur: 6 } }, classNames: { content: 'sheet', header: 'sheet-head' } }),
    Drawer: Drawer.extend({ defaultProps: { position: 'right', size: 'lg', offset: 10, radius: 12, overlayProps: { backgroundOpacity: 0.6, blur: 4 } }, classNames: { content: 'sheet', header: 'sheet-head' } }),
    Button: Button.extend({ defaultProps: { radius: 8 }, classNames: { root: 'btn' } }),
  },
});
