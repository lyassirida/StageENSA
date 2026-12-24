import { createTheme, Button, Card, Drawer, Modal, Table, type MantineColorsTuple } from '@mantine/core';

// The violet of the sign-in page.
const iris: MantineColorsTuple = [
  '#f1efff', '#e0dcff', '#c4bcff', '#a99dff', '#9486fb', '#7a66f0', '#6f5ce6', '#6450d4', '#5643b8', '#46369a',
];
// Neutral, near-black surfaces of the sign-in page.
const night: MantineColorsTuple = [
  '#eceefa', '#c3c7dd', '#9298b5', '#666c8a', '#2a313b', '#1d232c', '#141b24', '#0f141b', '#090c10', '#06080b',
];

export const theme = createTheme({
  primaryColor: 'iris',
  primaryShade: 5,
  colors: { iris, dark: night },
  fontFamily: "'Geist Variable', system-ui, sans-serif",
  headings: { fontFamily: "'Sora Variable', 'Geist Variable', system-ui, sans-serif", fontWeight: '600' },
  defaultRadius: 'sm',
  cursorType: 'pointer',
  components: {
    Card: Card.extend({ defaultProps: { radius: 12, padding: 'lg' }, classNames: { root: 'glass' } }),
    Table: Table.extend({ defaultProps: { verticalSpacing: 'md', horizontalSpacing: 'md' } }),
    Modal: Modal.extend({ defaultProps: { centered: true, radius: 12, overlayProps: { backgroundOpacity: 0.6, blur: 8 } }, classNames: { content: 'sheet', header: 'sheet-head' } }),
    Drawer: Drawer.extend({ defaultProps: { position: 'right', size: 'lg', offset: 10, radius: 12, overlayProps: { backgroundOpacity: 0.55, blur: 6 } }, classNames: { content: 'sheet', header: 'sheet-head' } }),
    Button: Button.extend({ defaultProps: { radius: 'md' }, classNames: { root: 'btn' } }),
  },
});
