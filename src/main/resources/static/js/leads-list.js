const selectAll = document.getElementById('selectAll');
const boxes = Array.from(document.querySelectorAll('.lead-select'));
const deleteSelected = document.getElementById('deleteSelected');

function refresh() {
    const checked = boxes.filter(box => box.checked).length;
    deleteSelected.disabled = checked === 0;
    selectAll.checked = checked > 0 && checked === boxes.length;
    selectAll.indeterminate = checked > 0 && checked < boxes.length;
}

selectAll.addEventListener('change', () => {
    boxes.forEach(box => box.checked = selectAll.checked);
    refresh();
});
boxes.forEach(box => box.addEventListener('change', refresh));
// Also runs when the browser restores checkboxes after Back.
window.addEventListener('pageshow', refresh);
