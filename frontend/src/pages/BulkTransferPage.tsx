import React, { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Divider,
  FormControl,
  Grid,
  InputLabel,
  MenuItem,
  Paper,
  Select,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import DeleteIcon from '@mui/icons-material/Delete';
import SendIcon from '@mui/icons-material/Send';
import { useMutation, useQuery } from '@tanstack/react-query';
import { getAccountsByCustomer } from '../api/accountApi';
import { processBulkTransfer } from '../api/transactionApi';
import { useAuth } from '../hooks/useAuth';
import MainLayout from '../components/Layout/MainLayout';
import type { BulkTransferItem, TransactionResponse } from '../types';

const emptyItem = (): BulkTransferItem => ({
  targetAccountId: '',
  targetAccountNumber: '',
  amount: 0,
  description: '',
});

const BulkTransferPage: React.FC = () => {
  const { user } = useAuth();
  const [sourceAccountId, setSourceAccountId] = useState('');
  const [items, setItems] = useState<BulkTransferItem[]>([emptyItem()]);
  const [results, setResults] = useState<TransactionResponse[]>([]);

  const { data: accounts } = useQuery({
    queryKey: ['accounts', user?.customerId],
    queryFn: () => getAccountsByCustomer(user!.customerId),
    enabled: Boolean(user?.customerId),
  });

  const activeAccounts = (accounts ?? []).filter((account) => account.accountStatus === 'ACTIVE');

  const mutation = useMutation({
    mutationFn: () =>
      processBulkTransfer({
        idempotencyKey: crypto.randomUUID(),
        sourceAccountId,
        sourceAccountNumber:
          activeAccounts.find((account) => account.accountId === sourceAccountId)?.accountNumber ?? '',
        items: items.filter((item) =>
          Boolean(item.targetAccountId) && Number(item.amount) > 0
        ),
      }),
    onSuccess: (response) => setResults(response),
  });

  const updateItem = (index: number, field: keyof BulkTransferItem, value: string | number) => {
    setItems((current) =>
      current.map((item, itemIndex) =>
        itemIndex === index ? { ...item, [field]: value } : item
      )
    );
  };

  const valid =
    Boolean(sourceAccountId) &&
    items.some((item) => Boolean(item.targetAccountId) && Number(item.amount) > 0);

  return (
    <MainLayout>
      <Box maxWidth={900} mx="auto">
        <Box
          sx={{
            background: 'linear-gradient(135deg, #1A237E 0%, #1565C0 100%)',
            borderRadius: 3,
            p: 3,
            mb: 3,
            color: '#fff',
          }}
        >
          <Typography variant="h5" fontWeight={700}>Bulk Transfer</Typography>
          <Typography variant="body2" sx={{ color: 'rgba(255,255,255,.75)' }}>
            Submit multiple account transfers in one idempotent request
          </Typography>
        </Box>

        <Paper elevation={0} sx={{ p: 3, mb: 3, borderRadius: 3, border: '1px solid #E8EBF0' }}>
          <FormControl fullWidth>
            <InputLabel>Source Account</InputLabel>
            <Select
              label="Source Account"
              value={sourceAccountId}
              onChange={(event) => setSourceAccountId(event.target.value)}
            >
              {activeAccounts.map((account) => (
                <MenuItem key={account.accountId} value={account.accountId}>
                  {account.accountNumber} - {account.accountType} - {account.currency} {account.balance}
                </MenuItem>
              ))}
            </Select>
          </FormControl>

          <Divider sx={{ my: 3 }} />

          {items.map((item, index) => (
            <Grid container spacing={2} key={index} alignItems="center" sx={{ mb: 2 }}>
              <Grid item xs={12} md={3}>
                <TextField
                  fullWidth
                  label="Target Account ID"
                  value={item.targetAccountId ?? ''}
                  onChange={(event) => updateItem(index, 'targetAccountId', event.target.value)}
                />
              </Grid>
              <Grid item xs={12} md={2}>
                <TextField
                  fullWidth
                  label="Display Number"
                  value={item.targetAccountNumber ?? ''}
                  onChange={(event) => updateItem(index, 'targetAccountNumber', event.target.value)}
                />
              </Grid>
              <Grid item xs={12} md={2}>
                <TextField
                  fullWidth
                  type="number"
                  label="Amount"
                  value={item.amount || ''}
                  onChange={(event) => updateItem(index, 'amount', Number(event.target.value))}
                />
              </Grid>
              <Grid item xs={12} md={4}>
                <TextField
                  fullWidth
                  label="Description"
                  value={item.description ?? ''}
                  onChange={(event) => updateItem(index, 'description', event.target.value)}
                />
              </Grid>
              <Grid item xs={12} md={1}>
                <Button
                  color="error"
                  onClick={() => setItems((current) => current.filter((_, itemIndex) => itemIndex !== index))}
                  disabled={items.length === 1}
                  sx={{ minWidth: 40 }}
                >
                  <DeleteIcon />
                </Button>
              </Grid>
            </Grid>
          ))}

          <Box display="flex" justifyContent="space-between" mt={2}>
            <Button
              startIcon={<AddIcon />}
              onClick={() => setItems((current) => [...current, emptyItem()])}
            >
              Add Recipient
            </Button>
            <Button
              variant="contained"
              startIcon={<SendIcon />}
              disabled={!valid || mutation.isPending}
              onClick={() => mutation.mutate()}
            >
              Submit Bulk Transfer
            </Button>
          </Box>
        </Paper>

        {mutation.error && (
          <Alert severity="error" sx={{ mb: 3 }}>
            {mutation.error instanceof Error ? mutation.error.message : 'Bulk transfer failed'}
          </Alert>
        )}

        {results.length > 0 && (
          <Paper elevation={0} sx={{ borderRadius: 3, border: '1px solid #E8EBF0' }}>
            <Box p={2.5}>
              <Typography variant="h6" fontWeight={700}>Results</Typography>
            </Box>
            <TableContainer>
              <Table>
                <TableHead>
                  <TableRow>
                    <TableCell>Reference</TableCell>
                    <TableCell>Recipient</TableCell>
                    <TableCell align="right">Amount</TableCell>
                    <TableCell>Status</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {results.map((transaction) => (
                    <TableRow key={transaction.id}>
                      <TableCell>{transaction.referenceNumber}</TableCell>
                      <TableCell>{transaction.targetAccountNumber ?? transaction.targetAccountId ?? '—'}</TableCell>
                      <TableCell align="right">{transaction.amount} {transaction.currency}</TableCell>
                      <TableCell>
                        <Chip
                          label={transaction.status}
                          color={transaction.status === 'COMPLETED' ? 'success' : transaction.status === 'FAILED' ? 'error' : 'warning'}
                          size="small"
                        />
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          </Paper>
        )}
      </Box>
    </MainLayout>
  );
};

export default BulkTransferPage;
