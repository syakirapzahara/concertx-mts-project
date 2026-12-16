package com.concertx.app.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.concertx.app.data.DatabaseHelper
import com.concertx.app.data.SessionManager
import com.concertx.app.databinding.FragmentTransactionBinding
import com.concertx.app.model.TransactionItem

/**
 * Transaction Section.
 * Lists the logged-in user's transactions from SQLite. Each row supports
 * updating the quantity (with inline field error validation) and deleting
 * (with a confirmation dialog). Shows an empty-state message when the user
 * has no transactions.
 */
class TransactionFragment : Fragment() {

    private var _binding: FragmentTransactionBinding? = null
    private val binding get() = _binding!!

    private lateinit var db: DatabaseHelper
    private lateinit var session: SessionManager
    private lateinit var adapter: TransactionAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransactionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        db = DatabaseHelper.getInstance(requireContext())
        session = SessionManager(requireContext())

        adapter = TransactionAdapter(
            emptyList(),
            onUpdate = { trx, etQty -> updateTransaction(trx, etQty) },
            onDelete = { trx -> confirmDelete(trx) }
        )
        binding.rvTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTransactions.adapter = adapter

        loadTransactions()
    }

    private fun loadTransactions() {
        val userId = session.getUserId()
        val list = db.getTransactionsForUser(userId)
        binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        binding.rvTransactions.visibility = if (list.isEmpty()) View.GONE else View.VISIBLE
        adapter.update(list)
    }

    private fun updateTransaction(trx: TransactionItem, etQty: EditText) {
        val qtyText = etQty.text.toString().trim()

        // Validation: quantity must be filled (inline field error).
        if (qtyText.isEmpty()) {
            etQty.error = "Quantity must be filled"
            etQty.requestFocus()
            return
        }
        // Validation: quantity must be a number greater than 0 (inline field error).
        val qty = qtyText.toIntOrNull()
        if (qty == null || qty <= 0) {
            etQty.error = "Quantity must be a number greater than 0"
            etQty.requestFocus()
            return
        }

        etQty.error = null
        db.updateTransactionQuantity(trx.transactionId, qty)
        toast("Transaction updated")
        loadTransactions()
    }

    private fun confirmDelete(trx: TransactionItem) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete transaction")
            .setMessage("Are you sure you want to delete this ticket for \"${trx.title}\"?")
            .setPositiveButton("Delete") { _, _ ->
                db.deleteTransaction(trx.transactionId)
                toast("Transaction deleted")
                loadTransactions()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onResume() {
        super.onResume()
        loadTransactions()
    }

    private fun toast(msg: String) =
        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
