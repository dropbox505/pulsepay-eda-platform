import jsPDF from 'jspdf';
import autoTable from 'jspdf-autotable';
import type { TransactionResponse } from '../types';

const BLUE: [number, number, number] = [26, 35, 126];
const BLUE_MID: [number, number, number] = [21, 101, 192];
const GREEN: [number, number, number] = [46, 125, 50];
const RED: [number, number, number] = [198, 40, 40];
const GREY_BG: [number, number, number] = [249, 250, 251];
const GREY_TEXT: [number, number, number] = [100, 100, 100];

function fmt(amount: number, currency = 'INR'): string {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency }).format(amount);
}

function fmtDate(str?: string): string {
  if (!str) return '—';
  return new Intl.DateTimeFormat('en-IN', { dateStyle: 'long', timeStyle: 'short' }).format(
    new Date(str)
  );
}

function isCreditTx(tx: TransactionResponse): boolean {
  return tx.type === 'DEPOSIT' || tx.type === 'INTEREST_CREDIT';
}

/** Downloads a single-transaction receipt PDF */
export function downloadTransactionReceipt(
  tx: TransactionResponse,
  accountHolder = ''
): void {
  const doc = new jsPDF({ orientation: 'portrait', unit: 'mm', format: 'a4' });
  const W = doc.internal.pageSize.getWidth();
  const credit = isCreditTx(tx);

  // ── Header band ────────────────────────────────────────────────────────────
  doc.setFillColor(...BLUE);
  doc.rect(0, 0, W / 2, 50, 'F');
  doc.setFillColor(...BLUE_MID);
  doc.rect(W / 2, 0, W / 2, 50, 'F');

  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(22);
  doc.text('PulsePay', 15, 20);

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(11);
  doc.text('Transaction Receipt', 15, 30);

  // Status badge
  const badgeColor =
    tx.status === 'COMPLETED' ? ([76, 175, 80] as [number, number, number])
    : tx.status === 'FAILED'    ? ([244, 67, 54] as [number, number, number])
    :                             ([255, 193, 7]  as [number, number, number]);
  doc.setFillColor(...badgeColor);
  doc.roundedRect(W - 55, 16, 40, 12, 3, 3, 'F');
  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9);
  doc.text(tx.status, W - 35, 24.5, { align: 'center' });

  // ── Amount ─────────────────────────────────────────────────────────────────
  doc.setTextColor(...(credit ? GREEN : RED));
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(34);
  doc.text(`${credit ? '+' : '-'}${fmt(tx.amount, tx.currency)}`, W / 2, 80, {
    align: 'center',
  });

  doc.setTextColor(...GREY_TEXT);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(12);
  doc.text(tx.type.replace(/_/g, ' '), W / 2, 92, { align: 'center' });

  doc.setFont('courier', 'normal');
  doc.setFontSize(9);
  doc.setTextColor(70, 70, 70);
  doc.text(tx.referenceNumber, W / 2, 101, { align: 'center' });

  // ── Divider ────────────────────────────────────────────────────────────────
  doc.setDrawColor(220, 220, 220);
  doc.line(15, 109, W - 15, 109);

  // ── Section title ──────────────────────────────────────────────────────────
  doc.setTextColor(...BLUE);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(10);
  doc.text('TRANSACTION DETAILS', 15, 119);

  // ── Detail rows ────────────────────────────────────────────────────────────
  const rows: [string, string][] = [
    ['Transaction ID',   tx.id],
    ['Reference Number', tx.referenceNumber],
    ['Type',             tx.type.replace(/_/g, ' ')],
    ['Channel',          tx.channel ?? '—'],
    ['Source Account',   tx.sourceAccountNumber],
    ['Target Account',   tx.targetAccountNumber ?? '—'],
    ['Currency',         tx.currency],
    ['Fee Amount',       tx.feeAmount ? fmt(tx.feeAmount, tx.currency) : '—'],
    ['Description',      tx.description ?? '—'],
    ['Initiated At',     fmtDate(tx.initiatedAt)],
    ['Completed At',     fmtDate(tx.completedAt)],
  ];
  if (accountHolder) rows.push(['Account Holder', accountHolder]);
  if (tx.failureReason) rows.push(['Failure Reason', tx.failureReason]);

  let y = 129;
  rows.forEach(([label, value], i) => {
    if (i % 2 === 0) {
      doc.setFillColor(...GREY_BG);
      doc.rect(15, y - 5, W - 30, 10, 'F');
    }
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(8);
    doc.setTextColor(...GREY_TEXT);
    doc.text(label, 20, y);

    doc.setFont('helvetica', 'normal');
    doc.setTextColor(30, 30, 30);
    doc.text(String(value).substring(0, 65), 85, y);
    y += 10;
  });

  // ── Footer ─────────────────────────────────────────────────────────────────
  const footerY = y + 10;
  doc.setFillColor(...GREY_BG);
  doc.rect(0, footerY - 5, W, 25, 'F');
  doc.setFontSize(7.5);
  doc.setTextColor(130, 130, 130);
  doc.setFont('helvetica', 'normal');
  doc.text(`Generated: ${fmtDate(new Date().toISOString())}`, 15, footerY + 4);
  doc.text(
    'This is a system-generated receipt. PulsePay Digital Banking Platform.',
    15,
    footerY + 11
  );

  doc.save(`pulsepay-receipt-${tx.referenceNumber}.pdf`);
}

/** Downloads filtered transaction list as a statement PDF */
export function downloadTransactionStatement(
  transactions: TransactionResponse[],
  accountNumber: string,
  filters: { status: string; type: string }
): void {
  const doc = new jsPDF({ orientation: 'landscape', unit: 'mm', format: 'a4' });
  const W = doc.internal.pageSize.getWidth();
  const H = doc.internal.pageSize.getHeight();

  // ── Header band ────────────────────────────────────────────────────────────
  doc.setFillColor(...BLUE);
  doc.rect(0, 0, W / 2, 35, 'F');
  doc.setFillColor(...BLUE_MID);
  doc.rect(W / 2, 0, W / 2, 35, 'F');

  doc.setTextColor(255, 255, 255);
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(18);
  doc.text('PulsePay', 15, 15);
  doc.setFont('helvetica', 'normal');
  doc.setFontSize(10);
  doc.text('Transaction Statement', 15, 24);

  doc.setFontSize(9);
  doc.setTextColor(200, 220, 255);
  doc.text(`Account: ${accountNumber}`, W - 15, 15, { align: 'right' });
  doc.text(`Generated: ${new Date().toLocaleString('en-IN')}`, W - 15, 24, { align: 'right' });

  // ── Filter summary ─────────────────────────────────────────────────────────
  doc.setTextColor(70, 70, 70);
  doc.setFontSize(8.5);
  doc.text(
    `Type: ${filters.type}  ·  Status: ${filters.status}  ·  Total: ${transactions.length} transaction(s)`,
    15,
    43
  );

  // ── Summary totals ─────────────────────────────────────────────────────────
  const totalCredit = transactions
    .filter(isCreditTx)
    .reduce((s, t) => s + t.amount, 0);
  const totalDebit = transactions
    .filter((t) => !isCreditTx(t))
    .reduce((s, t) => s + t.amount, 0);

  // ── Table ──────────────────────────────────────────────────────────────────
  const result = autoTable(doc, {
    startY: 49,
    head: [['Date', 'Reference', 'Type', 'Description', 'Amount', 'Status']],
    body: transactions.map((tx) => {
      const credit = isCreditTx(tx);
      return [
        fmtDate(tx.createdAt),
        tx.referenceNumber.slice(0, 22),
        tx.type.replace(/_/g, ' '),
        (tx.description ?? '—').substring(0, 42),
        `${credit ? '+' : '-'}${fmt(tx.amount, tx.currency)}`,
        tx.status,
      ];
    }),
    headStyles: {
      fillColor: BLUE,
      textColor: [255, 255, 255],
      fontStyle: 'bold',
      fontSize: 8,
    },
    bodyStyles: { fontSize: 8 },
    alternateRowStyles: { fillColor: GREY_BG },
    columnStyles: {
      0: { cellWidth: 38 },
      1: { cellWidth: 58, font: 'courier', fontSize: 7.5 },
      2: { cellWidth: 32 },
      3: { cellWidth: 70 },
      4: { cellWidth: 36, halign: 'right' },
      5: { cellWidth: 26 },
    },
    didParseCell(data) {
      if (data.section !== 'body') return;
      if (data.column.index === 4) {
        data.cell.styles.textColor = data.cell.text[0].startsWith('+') ? GREEN : RED;
      }
      if (data.column.index === 5) {
        const s = data.cell.text[0];
        if (s === 'COMPLETED') data.cell.styles.textColor = GREEN;
        else if (s === 'FAILED') data.cell.styles.textColor = RED;
        else if (s === 'REVERSED') data.cell.styles.textColor = [245, 124, 0];
      }
    },
    didDrawPage(data) {
      const total = doc.getNumberOfPages();
      doc.setFontSize(7);
      doc.setTextColor(150, 150, 150);
      doc.text(
        `Page ${data.pageNumber} of ${total}  ·  PulsePay Digital Banking Platform`,
        W / 2,
        H - 6,
        { align: 'center' }
      );
    },
  });

  // ── Post-table summary ─────────────────────────────────────────────────────
  const afterTableY: number =
    (result as unknown as { finalY?: number } | undefined)?.finalY
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    ?? (doc as any).lastAutoTable?.finalY
    ?? 150;

  const sumY = afterTableY + 10;
  doc.setFont('helvetica', 'bold');
  doc.setFontSize(9);
  doc.setTextColor(...BLUE);
  doc.text('Summary', 15, sumY);

  doc.setFont('helvetica', 'normal');
  doc.setFontSize(9);
  doc.setTextColor(...GREEN);
  doc.text(`Total Credits: ${fmt(totalCredit)}`, 15, sumY + 8);
  doc.setTextColor(...RED);
  doc.text(`Total Debits: ${fmt(totalDebit)}`, 85, sumY + 8);
  doc.setTextColor(70, 70, 70);
  const net = totalCredit - totalDebit;
  doc.setTextColor(net >= 0 ? GREEN[0] : RED[0], net >= 0 ? GREEN[1] : RED[1], net >= 0 ? GREEN[2] : RED[2]);
  doc.text(`Net: ${net >= 0 ? '+' : ''}${fmt(net)}`, 165, sumY + 8);

  const dateStr = new Date().toISOString().slice(0, 10);
  doc.save(`pulsepay-statement-${accountNumber}-${dateStr}.pdf`);
}
