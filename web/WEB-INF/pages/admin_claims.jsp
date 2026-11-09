<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Claims"/>
<%@ include file="../includes/header.jsp" %>
<h1 class="h3 mb-1">Claims <span class="badge bg-secondary fs-6">read-only</span></h1>
<p class="text-muted">Administrators can see every claim but cannot approve or reject one.</p>
<form method="get" action="${ctx}/admin/claims" class="row g-2 mb-3">
    <div class="col-md-6"><input type="search" class="form-control" name="q" placeholder="Item or claimant name" value="<c:out value='${q}'/>"></div>
    <div class="col-md-3">
        <select class="form-select" name="status" aria-label="Status">
            <option value="">Any status</option>
            <c:forEach var="s" items="${['PENDING', 'APPROVED', 'REJECTED']}"><option value="${s}" ${s == status ? 'selected' : ''}>${s}</option></c:forEach>
        </select>
    </div>
    <div class="col-md-2 d-grid"><button type="submit" class="btn btn-outline-secondary">Filter</button></div>
</form>
<table class="table table-sm align-middle">
    <thead>
        <tr>
            <th><a href="<c:out value='${base}sort=item&dir=${param.sort == "item" && param.dir == "asc" ? "desc" : "asc"}'/>">Item</a></th>
            <th><a href="<c:out value='${base}sort=claimant&dir=${param.sort == "claimant" && param.dir == "asc" ? "desc" : "asc"}'/>">Claimant</a></th>
            <th><a href="<c:out value='${base}sort=status&dir=${param.sort == "status" && param.dir == "asc" ? "desc" : "asc"}'/>">Status</a></th>
            <th>Submitted</th>
            <th>Handled by</th>
        </tr>
    </thead>
    <tbody>
        <c:forEach var="cl" items="${pg.items}">
            <tr>
                <td><a href="${ctx}/app/items/view?id=${cl.itemId}"><c:out value="${cl.itemName}"/></a></td>
                <td><c:out value="${cl.claimantName}"/></td>
                <td><c:out value="${cl.status}"/></td>
                <td><c:out value="${cl.createdDisplay}"/></td>
                <td><c:out value="${cl.decidedByName}" default="-"/></td>
            </tr>
        </c:forEach>
    </tbody>
</table>
<%@ include file="../includes/pager.jsp" %>
<%@ include file="../includes/footer.jsp" %>
