<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="http://java.sun.com/jsp/jstl/core" %>
<c:set var="title" value="Claims queue"/>
<%@ include file="../includes/header.jsp" %>
<h1 class="h3 mb-3">Claims queue</h1>
<form method="get" action="${ctx}/staff/claims" class="row g-2 mb-3">
    <div class="col-md-6"><input type="search" class="form-control" name="q" placeholder="Item or claimant name" value="<c:out value='${q}'/>"></div>
    <div class="col-md-3">
        <select class="form-select" name="status" aria-label="Status">
            <c:forEach var="s" items="${['PENDING', 'APPROVED', 'REJECTED', 'ALL']}">
                <option value="${s}" ${s == status ? 'selected' : ''}>${s}</option>
            </c:forEach>
        </select>
    </div>
    <div class="col-md-2 d-grid"><button type="submit" class="btn btn-outline-secondary">Filter</button></div>
</form>
<c:choose>
    <c:when test="${empty pg.items}"><p class="text-muted">No claims here.</p></c:when>
    <c:otherwise>
        <table class="table table-sm align-middle">
            <thead>
                <tr>
                    <th><a href="<c:out value='${base}sort=item&dir=${param.sort == "item" && param.dir == "asc" ? "desc" : "asc"}'/>">Item</a></th>
                    <th><a href="<c:out value='${base}sort=claimant&dir=${param.sort == "claimant" && param.dir == "asc" ? "desc" : "asc"}'/>">Claimant</a></th>
                    <th>Item status</th>
                    <th>Submitted</th>
                    <th><a href="<c:out value='${base}sort=status&dir=${param.sort == "status" && param.dir == "asc" ? "desc" : "asc"}'/>">Claim</a></th>
                    <th></th>
                </tr>
            </thead>
            <tbody>
                <c:forEach var="cl" items="${pg.items}">
                    <tr>
                        <td><c:out value="${cl.itemName}"/></td>
                        <td><c:out value="${cl.claimantName}"/></td>
                        <td><c:out value="${cl.itemStatus}"/><c:if test="${cl.itemVerified}"> &middot; verified</c:if></td>
                        <td><c:out value="${cl.createdDisplay}"/></td>
                        <td><c:out value="${cl.status}"/></td>
                        <td class="text-end"><a class="btn btn-sm btn-primary" href="${ctx}/staff/claims/review?id=${cl.id}">Review</a></td>
                    </tr>
                </c:forEach>
            </tbody>
        </table>
    </c:otherwise>
</c:choose>
<%@ include file="../includes/pager.jsp" %>
<%@ include file="../includes/footer.jsp" %>
