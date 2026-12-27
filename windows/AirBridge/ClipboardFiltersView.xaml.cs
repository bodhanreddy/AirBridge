using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;

namespace AirBridge
{
    /// <summary>The Clipboard tab: copied text that matches a rule is never sent.</summary>
    public partial class ClipboardFiltersView : UserControl
    {
        public ClipboardFiltersView()
        {
            InitializeComponent();
            RefreshList();
        }

        private void RefreshList()
        {
            FiltersList.ItemsSource = null;
            FiltersList.ItemsSource = ClipboardManager.Filters;
        }

        private void Add_Click(object sender, RoutedEventArgs e) => Add();

        private void Keyword_KeyDown(object sender, KeyEventArgs e)
        {
            if (e.Key != Key.Enter) return;
            Add();
            e.Handled = true;
        }

        private void Add()
        {
            if (string.IsNullOrWhiteSpace(KeywordInput.Text)) return;

            ClipboardManager.Filters.Add(new ClipboardFilter
            {
                Type = (FilterType)TypeCombo.SelectedIndex,
                Keyword = KeywordInput.Text
            });

            ClipboardManager.SaveFilters();
            KeywordInput.Text = "";
            RefreshList();
        }

        private void Delete_Click(object sender, RoutedEventArgs e)
        {
            if ((sender as Button)?.DataContext is ClipboardFilter filter)
            {
                ClipboardManager.Filters.Remove(filter);
                ClipboardManager.SaveFilters();
                RefreshList();
            }
        }
    }
}
